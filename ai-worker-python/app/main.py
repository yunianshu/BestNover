import asyncio
import json
import logging
import re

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
from app.prompts.chapter import CHAPTER_SYSTEM_PROMPT, CHAPTER_USER_PROMPT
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
    totalChapters: int | None = None  # 全书总章数(用于节奏分布),缺省按20算
    volumeLen: int | None = None  # 每卷章数(>0 且 <全书时节拍按卷循环),2026-06-26


class SyncOutlineReviewRequest(BaseModel):
    context: str
    outlineJson: str  # 待审查大纲 JSON 文本
    passScore: float = 8.0


def _compute_beat_instruction(chapter_no: int, total: int | None, volume_len: int | None = None) -> str:
    """按本章在全卷中的位置,强制对应叙事节拍。避免全书被填成 midpoint 或单调 rising。
    分布:前1-2章catalyst → 上升期(rising/fun_and_games/bad_guys_close_in 周期性起伏)
    → 中点1-2章midpoint → 中后段all_is_lost/dark_night → 终章finale。

    上升期细分(节拍多样性修复):此前的第3-(tot-4)章全判为 rising,
    LLM 严格服从导致连续数十章单调 rising(实测第3-27章全 rising)。
    现按周期 P = max(5, round(tot/20)) 细分,每周期内:
      pos 0~P-4  → rising_action(主线推进,~60-70%)
      pos P-3~P-2 → fun_and_games(换节奏:能力展示/支线/趣味,~20-30%)
      pos P-1    → bad_guys_close_in(周期内小高潮:对手反击,~10%)
    """
    global_n = chapter_no
    tot = total or 20
    # 卷级节拍(2026-06-26):若声明卷长且小于全书,按"卷内位置"算节拍,每卷自成完整
    # Save-the-Cat 周期,避免 2000 章全书单周期→近千章单调 rising。
    vlen = volume_len or 0
    if 0 < vlen < tot:
        n = ((chapter_no - 1) % vlen) + 1
        tot = vlen
    else:
        n = chapter_no
    if n == 1:
        beat, desc = "catalyst", "全书开端:主角日常被打破,核心悬念/事件引爆,引入主线"
    elif n == 2:
        beat, desc = "catalyst", "开端延续:主角被迫卷入,做出第一个关键决定"
    elif n >= tot:
        beat, desc = "finale", "终局:主线冲突总爆发,核心伏笔兑现,情感弧线收束"
    elif n >= tot - 1:
        beat, desc = "finale", "终局高潮:与反派最终对决,真相大白"
    elif n >= tot - 2:
        beat, desc = "all_is_lost", "至暗时刻:主角陷入最大危机,看似全盘皆输(为终局反转蓄势)"
    elif n >= tot - 4:
        beat, desc = "dark_night", "低谷反弹:主角从至暗中找到新的决心与手段"
    elif n == max(3, tot // 2):
        beat, desc = "midpoint", "全卷中点转折:主角认知/目标发生根本性转变,赌注升级(中点转折仅此1章)"
    else:
        # 上升期:周期性子结构,避免数十章单调 rising
        p = max(5, round(tot / 20))
        pos = (n - 3) % p
        if pos == p - 1:
            beat, desc = "bad_guys_close_in", (
                "周期内小高潮(上升期收束):反派/对手强力反击,主角处境急转直下,"
                "前一阶段的进展被部分瓦解,迫使主角升级手段或改变策略")
        elif pos >= p - 3:
            beat, desc = "fun_and_games", (
                "上升期换节奏:主角展示/试探新能力或手段,穿插支线或趣味互动,"
                "在主线高压之间提供节奏缓冲,但不偏离主线目标")
        else:
            beat, desc = "rising_action", (
                "上升期主线推进:主角主动追查,障碍递进,线索与冲突层层加码,"
                "稳步积累势能,为周期末的对手反击蓄势")
    return (f"- 本章({global_n}, 卷内{n}/{tot})的 story_beat 必须填:「{beat}」\n"
            f"- 该节拍含义:{desc}\n"
            f"- 剧情必须体现该节拍的功能,不得写成平淡过渡。")


# ───────── 设定锁定与一致性后处理(发现#12/#13 修复) ─────────
# 通用机制:从上下文包的"硬性规则锁/全书设定锁定"段抽取形如
#   "SC-07：xxx(全书统一...)"  或  "SC-07 = xxx"  的声明,
#   生成强约束前置 + 写作后正则修正,压制 LLM 对核心设定的逐章重塑。

_SETTING_LOCK_HEADER = "【本章正文写作的最高约束 · 核心设定锁定(违反即废稿,逐字遵守)】"

_SETTING_RULE_RE = re.compile(
    r"(?m)^\s*[-·]?\s*([A-Za-z][A-Za-z0-9\-]{1,12}|[\u4e00-\u9fa5]{1,8})\s*[：:=]\s*(.+)$"
)


def _extract_setting_lock(context: str) -> str:
    """从上下文包里抓取'规则锁/设定锁定'段,提炼成强约束前置指令。
    只取明确带'全书统一/不得变更/禁止'等词的声明,避免误抓普通设定描述。"""
    if not context:
        return ""
    # 定位含锁定关键词的段落
    lock_segments = []
    for header_kw in ["硬性规则锁", "全书设定锁定", "规则锁", "核心设定"]:
        idx = context.find(header_kw)
        if idx < 0:
            continue
        chunk = context[idx: idx + 2000]
        # 切到下一个段落标题(##)为止
        nxt = chunk.find("\n## ")
        if nxt > 0:
            chunk = chunk[:nxt]
        lock_segments.append(chunk)
    if not lock_segments:
        return ""
    rules = []
    seen = set()
    for seg in lock_segments:
        for m in _SETTING_RULE_RE.finditer(seg):
            key, val = m.group(1).strip(), m.group(2).strip()
            # 仅保留带锁定语义的声明
            if any(w in val for w in ["全书统一", "不得变更", "禁止", "不可变更", "统一", "固定"]):
                full = f"{key}：{val}"
                if full not in seen:
                    seen.add(full)
                    rules.append(full)
    if not rules:
        return ""
    return _SETTING_LOCK_HEADER + "\n" + "\n".join(f"- {r}" for r in rules) + "\n(以上设定在本章正文中必须逐字保持,不得以任何理由改写、扩展或赋予新含义。)"


def _enforce_setting_consistency(content: str, context: str) -> str:
    """正文写作后,对核心设定做确定性一致性修正。
    当前针对项目已知的 SC-07 漂移做强力归一化;其余设定靠前置约束。
    SC-07 必须保持为「母亲苏黎的实验体编号」,不得写成倒计时/编号序列/组织代号/植入物等。"""
    if not content:
        return content
    # P0 题材隔离(2026-06-26):以下确定性修正仅对"七秒记忆"项目(SC-07)生效,
    # 其他题材(如仙侠)直接放行,避免把同名同年巧合文本改坏。
    # 通用设定锁定已由 _extract_setting_lock(前置注入,题材无关)负责。
    if "SC-07" not in (context or ""):
        return content
    fixed = content
    # 1) SC-07 相关:消除"SC-0701/SC-0702..."这种把 SC-07 当编号前缀的展开
    fixed = re.sub(r"SC[-\s]?07(\d{2,})", "SC-07", fixed)
    # 2) SC-07 后跟"ORG/年/组织"等后缀(变成组织代号),截掉
    fixed = re.sub(r"SC[-\s]?07[\-\s]?(?:ORG|ORG-\d{4}-\d{4}|\d{4})", "SC-07", fixed)
    # 3) 把"SC-07 的备份/SC-07 的遗物/SC-07 的编号/SC-07 相关"等把 SC-07 当成
    #    实体对象而非母亲编号的措辞,统一为指向母亲苏黎
    fixed = fixed.replace("SC-07的备份", "母亲苏黎的实验体档案SC-07")
    fixed = fixed.replace("SC-07 的备份", "母亲苏黎的实验体档案SC-07")
    fixed = fixed.replace("SC-07的遗物", "母亲苏黎的实验体档案SC-07")
    fixed = fixed.replace("SC-07 的遗物", "母亲苏黎的实验体档案SC-07")
    # 4) 母亲姓名漂移归一(已知别名→苏黎),复用 normalize 的别名表
    for alias in ["苏蕙兰", "苏慧", "苏婉清"]:
        if alias in fixed:
            fixed = fixed.replace(alias, "苏黎")
    # 5) 母亲死亡年份漂移
    fixed = fixed.replace("十五年前", "十年前")
    for bad_yr in ["1993年", "2003年", "2005年"]:
        if bad_yr in fixed:
            fixed = fixed.replace(bad_yr, "2016年")
    return fixed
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

    # 【设定锁定前置】从上下文包中检测已声明的核心设定,生成强约束前置指令,
    # 压制 LLM 在正文中对 SC-07/角色身份等核心设定的逐章幻觉式重塑。
    setting_lock = _extract_setting_lock(context)
    full_context = setting_lock + "\n\n" + context if setting_lock else context

    system_prompt = CHAPTER_SYSTEM_PROMPT.format(chapter_commit_schema=CHAPTER_COMMIT_SCHEMA)
    user_prompt = CHAPTER_USER_PROMPT.format(context_pack=full_context)
    messages = [
        {"role": "system", "content": system_prompt},
        {"role": "user", "content": user_prompt},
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

            # 【一致性后处理】对核心设定做确定性修正,消除 LLM 逐章幻觉式重塑。
            content = _enforce_setting_consistency(content, context)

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

    beat_instruction = _compute_beat_instruction(req.chapterNo, req.totalChapters, req.volumeLen)

    prompt = OUTLINE_GENERATION_PROMPT.format(
        context=req.context or "（上下文为空）",
        prev_summaries=req.prevSummaries or "（首章,无前序）",
        chapter_no=req.chapterNo,
        beat_instruction=beat_instruction,
        feedback_section=feedback_section,
    )
    messages = [
        {"role": "system", "content": "你是资深长篇网络小说结构编辑,只输出合法 JSON。"},
        {"role": "user", "content": prompt},
    ]

    # 解析失败重试一次(2026-06-26):实测约 2/9 候选因输出残缺/非法 JSON → 解析失败 → 0 分,
    # 浪费候选预算。这里在 JSON 解析失败时补一条纠正指令重试一次(与 write-chapter 短文重试同构)。
    max_attempts = 2
    raw_text = ""
    parsed = None
    for attempt in range(max_attempts):
        try:
            raw_text = await llm_client.chat(messages, json_mode=True, temperature=0.5, max_tokens=6500)
        except Exception as e:
            logger.warning("Generate outline LLM call failed (attempt %d): %s", attempt + 1, e)
            if attempt == max_attempts - 1:
                raise RuntimeError(f"大纲生成 LLM 调用失败: {e}")
            continue
        try:
            parsed = parse_json(raw_text)
        except Exception as e:
            logger.warning("Outline JSON parse failed (attempt %d): %s", attempt + 1, e)
            parsed = None
        if parsed is not None:
            break
        if attempt < max_attempts - 1:
            logger.info("Outline JSON invalid/truncated, retrying once with corrective instruction")
            messages = messages + [
                {"role": "assistant", "content": raw_text},
                {"role": "user", "content": (
                    "上一次输出不是完整、合法、可解析的 JSON(花括号未闭合 / 字段缺失 / 被截断)。"
                    "请只输出一个完整的 JSON 对象,确保 title、summary、key_events(至少5条)、"
                    "chapter_hook、foreshadowing_field、power_progression、story_beat 等字段齐全,"
                    "花括号与引号成对闭合,不要任何解释文字或 markdown 代码块。"
                )},
            ]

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

    # 2026-06-26 重大修复:审查 JSON 经常被截断(原 max_tokens=1500 对详细中文审查太小),
    # 解析失败 → overall_score=None → 后端记 0 分 → 大纲被错误拒收、过门率被严重压低。
    # 实测同份大纲被截断时记 0/无效,不截断时真实得分 8.0~8.6。现提到 4000 tokens +
    # 解析失败重试(要求精简),从根上消除"截断→0"的假性低分。
    # 复盘(同日):即便 4000 tokens,MiniMax anthropic-compat 端点仍会偶发返回 ~200 字的
    # 残缺响应(服务端截断,非 token 限制),单次失败率约 30% → 0 分抖动。故重试次数提到 4,
    # 残留失败率从 0.3^2≈9% 降到 0.3^4≈0.8%。
    max_attempts = 4
    raw_text = ""
    parsed = None
    for attempt in range(max_attempts):
        try:
            raw_text = await llm_client.chat(messages, json_mode=True, temperature=0.3, max_tokens=4000)
        except Exception as e:
            logger.warning("Review outline LLM call failed (attempt %d): %s", attempt + 1, e)
            if attempt == max_attempts - 1:
                raise RuntimeError(f"大纲审查 LLM 调用失败: {e}")
            continue
        try:
            parsed = parse_json(raw_text)
        except Exception as e:
            logger.warning("Outline review JSON parse failed (attempt %d, raw len=%d): %s",
                           attempt + 1, len(raw_text), e)
            parsed = None
        if isinstance(parsed, dict):
            break
        if attempt < max_attempts - 1:
            logger.info("Review JSON truncated/invalid, retrying once with conciseness instruction")
            messages = messages + [
                {"role": "assistant", "content": raw_text},
                {"role": "user", "content": (
                    "上一次输出被截断或不是合法 JSON。请重新输出完整的评分 JSON,务必精简:"
                    "overall_score(数字)、verdict,以及 strengths/weaknesses/suggestions 各不超过 3 条、"
                    "每条不超过 40 字;花括号与引号成对闭合,不要任何解释文字。"
                )},
            ]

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
