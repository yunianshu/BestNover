import asyncio
import json
import logging

import redis
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse, StreamingResponse
from pydantic import BaseModel

from app.backend.client import BackendClient
from app.config import settings
from app.extractors.commit_extractor import extract_commit
from app.external_configs import discover_external_configs
from app.local_ai import discover_local_models, get_preset
from app.ai_flavor import detect_ai_flavor
from app.fallbacks import (
    fallback_chapter_content,
    fallback_deai_review,
    fallback_extract_commit,
    fallback_quality_review,
)
from app.jobs.worker import get_job_status, set_job_status, stop_event, worker_loop
from app.llm.client import LLMClient
from app.models import JobStatus
from app.prompts.chapter import CHAPTER_GENERATION_PROMPT
from app.prompts.commit import CHAPTER_COMMIT_SCHEMA
from app.prompts.outline import OUTLINE_GENERATION_PROMPT
from app.prompts.outline_review import OUTLINE_REVIEW_PROMPT
from app.prompts.revision import CHAPTER_REVISION_PROMPT, DEAI_REVISION_PROMPT
from app.reviewers.deai_reviewer import review_deai
from app.reviewers.quality_reviewer import review_quality
from app.utils import estimate_tokens, parse_json

logging.basicConfig(
    level=getattr(logging, settings.LOG_LEVEL.upper(), logging.INFO),
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger(__name__)

app = FastAPI(title="Novel AI Worker", version="0.2.0")


@app.middleware("http")
async def add_charset_middleware(request: Request, call_next):
    response = await call_next(request)
    ct = response.headers.get("content-type", "")
    if ct == "application/json":
        response.headers["content-type"] = "application/json; charset=utf-8"
    return response


@app.exception_handler(Exception)
async def global_exception_handler(request: Request, exc: Exception):
    logger.exception("Unhandled exception in %s %s: %s", request.method, request.url, exc)
    return JSONResponse(status_code=500, content={"detail": str(exc), "type": type(exc).__name__})


redis_client = redis.Redis(
    host=settings.REDIS_HOST,
    port=settings.REDIS_PORT,
    db=settings.REDIS_DB,
    decode_responses=True,
    socket_connect_timeout=3,
    socket_timeout=5,
)

llm_client = LLMClient(settings)
backend_client = BackendClient(settings)


def _api_key_available() -> bool:
    return bool(settings.LLM_API_KEY and settings.LLM_API_KEY.strip())


class LLMConfig(BaseModel):
    provider: str | None = None
    api_key: str | None = None
    base_url: str | None = None
    model: str | None = None
    embedding_model: str | None = None


class SyncWriteChapterRequest(BaseModel):
    contextPackContent: str
    contextPack: str | None = None
    chapterNo: int | None = None
    mode: str | None = "draft"


class SyncReviewRequest(BaseModel):
    content: str
    context: str | None = None
    styleProfile: str | None = None
    projectId: int | None = None


class SyncReviseRequest(BaseModel):
    content: str
    reviewFeedback: str
    revisionType: str | None = "quality"  # quality | deai


class SyncExtractCommitRequest(BaseModel):
    content: str
    chapterNo: int | None = None


class SyncOutlineRequest(BaseModel):
    context: str  # 世界观+角色+premise 拼接的上下文
    chapterNo: int
    prevSummaries: str = ""  # 前序大纲摘要
    feedback: str = ""  # 上一轮赛马反馈


class SyncOutlineReviewRequest(BaseModel):
    context: str
    outlineJson: str  # 待审查大纲 JSON 文本
    passScore: float = 8.0


@app.get("/health")
async def health():
    return {
        "status": "ok",
        "model": settings.LLM_MODEL,
        "api_key_available": _api_key_available(),
    }





@app.post("/config")
async def update_config(request: Request):
    try:
        raw = await request.body()
        logger.info("Received raw config body: %s", raw.decode() if raw else "<empty>")
        data = json.loads(raw) if raw else {}
    except Exception as e:
        logger.warning("Failed to parse config body: %s", e)
        data = {}
    settings.update_llm_config(
        provider=data.get("provider"),
        api_key=data.get("api_key"),
        base_url=data.get("base_url"),
        model=data.get("model"),
        embedding_model=data.get("embedding_model"),
    )
    llm_client.update_config(settings)
    logger.info("LLM config updated, provider=%s, model=%s, base_url=%s", settings.LLM_PROVIDER, settings.LLM_MODEL, settings.LLM_BASE_URL)
    return {
        "status": "ok",
        "provider": settings.LLM_PROVIDER,
        "base_url": settings.LLM_BASE_URL,
        "model": settings.LLM_MODEL,
        "embedding_model": settings.EMBEDDING_MODEL,
        "api_key_set": _api_key_available(),
    }


@app.get("/config")
async def get_config():
    return {
        "provider": settings.LLM_PROVIDER,
        "base_url": settings.LLM_BASE_URL,
        "model": settings.LLM_MODEL,
        "embedding_model": settings.EMBEDDING_MODEL,
        "api_key_set": _api_key_available(),
    }


def _count_chinese_chars(text: str) -> int:
    return sum(1 for c in text if "\u4e00" <= c <= "\u9fff")


async def _generate_chapter(messages: list) -> tuple[str, dict]:
    """调用 LLM 并解析 JSON；失败则抛出异常。"""
    text = await llm_client.chat(messages, json_mode=True, temperature=0.7, max_tokens=7500)
    data = parse_json(text)
    return text, data


@app.post("/sync/write-chapter")
async def sync_write_chapter(req: SyncWriteChapterRequest):
    context = req.contextPack or req.contextPackContent or "（上下文包为空）"
    if not _api_key_available():
        logger.info("Sync write chapter fallback (no API key)")
        return fallback_chapter_content(context, req.chapterNo)

    prompt = CHAPTER_GENERATION_PROMPT.format(
        context_pack=context, chapter_commit_schema=CHAPTER_COMMIT_SCHEMA
    )
    messages = [
        {"role": "system", "content": "你是专业长篇小说写作助手。"},
        {"role": "user", "content": prompt},
    ]

    last_error = None
    for attempt in range(2):
        try:
            text, data = await _generate_chapter(messages)
            content = data.get("content", "")
            chinese_chars = _count_chinese_chars(content)

            if chinese_chars < 3000:
                logger.warning("Chapter too short (%d Chinese chars), retrying once", chinese_chars)
                messages.append({"role": "assistant", "content": text})
                messages.append({
                    "role": "user",
                    "content": f"当前正文汉字数仅 {chinese_chars}，不足 3000。请在保留已有剧情的基础上，扩展场景、对话、心理描写与环境渲染，使汉字数达到 3500 以上，然后重新输出完整 JSON。"
                })
                text, data = await _generate_chapter(messages)
                content = data.get("content", "")
                chinese_chars = _count_chinese_chars(content)

            if chinese_chars < 3000:
                raise ValueError(f"章节字数不足：仅 {chinese_chars} 个汉字，要求至少 3000 字")

            return {
                "plan": data.get("plan", ""),
                "content": content,
                "commit": data.get("commit"),
            }
        except Exception as e:
            last_error = e
            logger.warning("Write chapter attempt %d failed: %s", attempt + 1, e)
            if attempt == 0:
                messages.append({"role": "assistant", "content": getattr(e, "__raw_response", "") or str(e)})
                messages.append({
                    "role": "user",
                    "content": "上次输出无法解析或不符合要求。请严格只输出合法 JSON，确保 content 字段为完整章节正文，然后重新输出。"
                })
    raise RuntimeError(f"章节生成失败，已重试：{last_error}")


@app.post("/sync/quality-review")
async def sync_quality_review(req: SyncReviewRequest):
    if not _api_key_available():
        logger.info("Sync quality review fallback (no API key)")
        return fallback_quality_review(req.content)

    try:
        review = await review_quality(llm_client, req.content, req.context or "")
        return review.model_dump()
    except Exception as e:
        logger.warning("LLM quality review failed, using fallback: %s", e)
        return fallback_quality_review(req.content)


@app.post("/sync/deai-review")
async def sync_deai_review(req: SyncReviewRequest):
    if not _api_key_available():
        logger.info("Sync deai review fallback (no API key)")
        return fallback_deai_review(req.content)

    try:
        review = await review_deai(llm_client, req.content, req.styleProfile or "")
        return review.model_dump()
    except Exception as e:
        logger.warning("LLM deai review failed, using fallback: %s", e)
        return fallback_deai_review(req.content)


@app.post("/sync/revise-chapter")
async def sync_revise_chapter(req: SyncReviseRequest):
    if not _api_key_available():
        raise RuntimeError("AI Worker 未配置 API Key，无法修订章节")

    prompt_template = CHAPTER_REVISION_PROMPT if req.revisionType == "quality" else DEAI_REVISION_PROMPT
    prompt = prompt_template.format(
        chapter_content=req.content,
        review_feedback=req.reviewFeedback,
    )
    messages = [
        {"role": "system", "content": "你是专业小说修订编辑。"},
        {"role": "user", "content": prompt},
    ]
    original_chars = _count_chinese_chars(req.content)
    last_error = None
    for attempt in range(3):
        text = await llm_client.chat(messages, json_mode=False, temperature=0.5, max_tokens=12000)
        content = text.strip()
        if content.startswith("```"):
            import re
            content = re.sub(r"^```(?:markdown)?\s*", "", content)
            content = re.sub(r"\s*```$", "", content)
            content = content.strip()

        chinese_chars = _count_chinese_chars(content)
        if chinese_chars >= 3000:
            return {"content": content}

        last_error = ValueError(f"修订后字数不足：仅 {chinese_chars} 个汉字，要求至少 3000 字")
        logger.warning(
            "Revise chapter attempt %d too short (raw_len=%d, chinese_chars=%d), retrying...",
            attempt + 1,
            len(text),
            chinese_chars,
        )
        messages.append({"role": "assistant", "content": content})
        messages.append({
            "role": "user",
            "content": f"当前修订后正文仅 {chinese_chars} 个汉字，不足 3000 字。请严格在保留已有剧情与修改的基础上，大幅扩展场景描写、对话、心理活动与环境渲染，使汉字数达到 3500 以上，然后重新输出完整正文。"
        })

    # 若多次修订仍无法达到字数要求，且原文字数已达标，则回退到原文，避免整批任务失败
    if original_chars >= 3000:
        logger.warning(
            "Revision failed to produce >=3000 chars after 3 attempts (original=%d chars), falling back to original content",
            original_chars,
        )
        return {"content": req.content}

    raise last_error


@app.post("/sync/extract-commit")
async def sync_extract_commit(req: SyncExtractCommitRequest):
    if not _api_key_available():
        logger.info("Sync extract commit fallback (no API key)")
        commit = fallback_extract_commit(req.content, req.chapterNo)
        return commit.model_dump()

    try:
        commit = await extract_commit(llm_client, req.content, req.chapterNo)
        return commit.model_dump()
    except Exception as e:
        logger.warning("LLM extract commit failed, using fallback: %s", e)
        commit = fallback_extract_commit(req.content, req.chapterNo)
        return commit.model_dump()


@app.post("/sync/generate-outline")
async def sync_generate_outline(req: SyncOutlineRequest):
    """生成单章大纲。返回大纲 JSON 文本(outline_text)与解析后的结构(parse_json 失败时为 null)。"""
    if not _api_key_available():
        raise RuntimeError("AI Worker API Key 不可用,无法生成大纲")

    feedback_section = ""
    if req.feedback.strip():
        feedback_section = "\n## 上一轮审查反馈(本轮必须改进)\n" + req.feedback

    prompt = OUTLINE_GENERATION_PROMPT.format(
        context=req.context or "（上下文为空）",
        prev_summaries=req.prevSummaries or "（首章,无前序）",
        chapter_no=req.chapterNo,
        feedback_section=feedback_section,
    )
    messages = [
        {"role": "system", "content": "你是资深长篇网络小说结构编辑,只输出合法 JSON。"},
        {"role": "user", "content": prompt},
    ]

    try:
        raw_text = await llm_client.chat(messages, json_mode=True, temperature=0.5, max_tokens=3000)
    except Exception as e:
        logger.warning("Generate outline LLM call failed: %s", e)
        raise RuntimeError(f"大纲生成 LLM 调用失败: {e}")

    parsed = None
    try:
        parsed = parse_json(raw_text)
    except Exception as e:
        logger.warning("Outline JSON parse failed (will return raw): %s", e)

    return {"outline_text": raw_text, "parsed": parsed}


@app.post("/sync/review-outline")
async def sync_review_outline(req: SyncOutlineReviewRequest):
    """审查单章大纲,返回结构化评分 JSON。"""
    if not _api_key_available():
        raise RuntimeError("AI Worker API Key 不可用,无法审查大纲")

    prompt = OUTLINE_REVIEW_PROMPT.format(
        context=req.context or "（上下文为空）",
        outline_json=req.outlineJson or "{}",
        pass_score=req.passScore,
    )
    messages = [
        {"role": "system", "content": "你是苛刻的长篇小说结构编辑,只输出合法 JSON。"},
        {"role": "user", "content": prompt},
    ]

    try:
        raw_text = await llm_client.chat(messages, json_mode=True, temperature=0.3, max_tokens=1500)
    except Exception as e:
        logger.warning("Review outline LLM call failed: %s", e)
        raise RuntimeError(f"大纲审查 LLM 调用失败: {e}")

    parsed = None
    try:
        parsed = parse_json(raw_text)
    except Exception as e:
        logger.warning("Outline review JSON parse failed: %s", e)

    if not isinstance(parsed, dict):
        # 解析失败兜底:返回低分标记,由后端判 invalid
        return {"overall_score": None, "verdict": "需修改", "summary": "审查 JSON 解析失败", "raw": raw_text}
    return parsed


@app.get("/local-models")
async def local_models():
    return await discover_local_models()


@app.get("/local-presets")
async def local_presets():
    from app.local_ai import LOCAL_PRESETS
    return {k: {"name": v["name"], "baseUrl": v["baseUrl"]} for k, v in LOCAL_PRESETS.items()}


class AiFlavorRequest(BaseModel):
    content: str


@app.post("/detect-ai-flavor")
async def detect_ai_flavor_endpoint(req: AiFlavorRequest):
    return detect_ai_flavor(req.content)


@app.get("/external-configs")
async def external_configs():
    return discover_external_configs()


class ApplyExternalConfigRequest(BaseModel):
    source: str


@app.post("/apply-external-config")
async def apply_external_config(req: ApplyExternalConfigRequest):
    configs = discover_external_configs()
    cfg = configs.get(req.source)
    if not cfg or not cfg.get("apiKeySet"):
        return JSONResponse(status_code=400, content={"message": "未找到有效的外部配置"})

    # Re-read raw config from source
    from app.external_configs import CONFIG_PATHS, PROVIDERS, _first_env, _read_json_file, _expand
    api_key = ""
    provider = cfg["provider"]
    base_url = cfg["baseUrl"]
    model = cfg["model"]

    if cfg.get("source", "").startswith("~/.claude"):
        data = _read_json_file(_expand("~/.claude/settings.json"))
        env = data.get("env", {})
        if req.source == "claude":
            api_key = env.get("ANTHROPIC_AUTH_TOKEN") or env.get("ANTHROPIC_API_KEY", "")
        else:
            api_key = env.get("OPENAI_API_KEY", "")
    elif cfg.get("source", "").startswith("~/.cursor"):
        data = _read_json_file(_expand("~/.cursor/settings.json"))
        env = data.get("env", {})
        if req.source == "claude":
            api_key = env.get("ANTHROPIC_AUTH_TOKEN") or env.get("ANTHROPIC_API_KEY", "")
        else:
            api_key = env.get("OPENAI_API_KEY", "")
    else:
        meta = PROVIDERS.get(req.source)
        if meta:
            api_key = _first_env(meta["apiKeyEnv"])

    settings.update_llm_config(
        provider=provider,
        api_key=api_key,
        base_url=base_url,
        model=model,
    )
    llm_client.update_config(settings)
    return {
        "status": "ok",
        "provider": settings.LLM_PROVIDER,
        "base_url": settings.LLM_BASE_URL,
        "model": settings.LLM_MODEL,
        "api_key_set": _api_key_available(),
    }


@app.get("/jobs/{job_id}/stream")
async def stream_job(job_id: str):
    async def event_generator():
        if not redis_client.exists(f"{settings.REDIS_JOB_KEY_PREFIX}{job_id}"):
            status = JobStatus(jobId=job_id, status="pending", message="等待任务入队")
            set_job_status(redis_client, status)
        while True:
            status = get_job_status(redis_client, job_id)
            yield f"data: {status.model_dump_json()}\n\n"
            if status.status in ("success", "failed"):
                yield f"data: {status.model_dump_json()}\n\n"
                break
            await asyncio.sleep(1)

    return StreamingResponse(
        event_generator(), media_type="text/event-stream"
    )


@app.on_event("startup")
async def startup_event():
    try:
        redis_client.ping()
        logger.info("Redis connected: %s:%s", settings.REDIS_HOST, settings.REDIS_PORT)
    except Exception as e:
        logger.warning("Redis not available: %s", e)
    asyncio.create_task(worker_loop(redis_client, llm_client, backend_client))


@app.on_event("shutdown")
async def shutdown_event():
    stop_event.set()
    await backend_client.close()
    logger.info("AI Worker shutdown")
