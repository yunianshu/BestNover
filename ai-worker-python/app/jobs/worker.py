import asyncio
import json
import logging
import threading
from typing import Any, Dict, List

import redis

from app.backend.client import BackendClient
from app.config import settings
from app.embeddings.builder import build_embedding, build_summary
from app.extractors.commit_extractor import extract_commit
from app.llm.client import LLMClient
from app.models import ChapterCommit, ContextPackItem, Job, JobStatus
from app.prompts.chapter import CHAPTER_SYSTEM_PROMPT, CHAPTER_USER_PROMPT
from app.prompts.commit import CHAPTER_COMMIT_SCHEMA
from app.reviewers.deai_reviewer import review_deai
from app.reviewers.quality_reviewer import review_quality
from app.utils import estimate_tokens, parse_json

logger = logging.getLogger(__name__)

stop_event = threading.Event()


def _job_result_type(job_type: str) -> str:
    return {
        "GENERATE_CONTEXT_PACK": "context_pack",
        "GENERATE_CHAPTER_CONTENT": "chapter_content",
        "EXTRACT_CHAPTER_COMMIT": "chapter_commit",
        "QUALITY_REVIEW_CHAPTER": "quality_review",
        "DEAI_REVIEW_CHAPTER": "deai_review",
        "BUILD_EMBEDDING": "embedding",
        "GENERATE_SUMMARY": "summary",
    }.get(job_type, job_type.lower())


def set_job_status(redis_client: redis.Redis, status: JobStatus) -> None:
    key = f"{settings.REDIS_JOB_KEY_PREFIX}{status.jobId}"
    redis_client.setex(key, 3600, status.model_dump_json())


def get_job_status(redis_client: redis.Redis, job_id: str) -> JobStatus:
    key = f"{settings.REDIS_JOB_KEY_PREFIX}{job_id}"
    data = redis_client.get(key)
    if data:
        return JobStatus.model_validate_json(data)
    return JobStatus(jobId=job_id, status="pending")


async def _update_step(
    redis_client: redis.Redis, job_id: str, step: str, message: str
) -> None:
    status = get_job_status(redis_client, job_id)
    status.status = "running"
    status.step = step
    status.message = message
    set_job_status(redis_client, status)
    logger.info("[%s] %s: %s", job_id, step, message)


def _item(
    item_type: str, title: str, content: str, priority: int = 0
) -> ContextPackItem:
    return ContextPackItem(
        itemType=item_type,
        title=title,
        content=content,
        priority=priority,
        tokenEstimate=estimate_tokens(content),
    )


def _build_context_pack(
    project: Dict[str, Any],
    task: Dict[str, Any],
    bible: List[Dict[str, Any]],
    characters: List[Dict[str, Any]],
    foreshadowings: List[Dict[str, Any]],
    plot_threads: List[Dict[str, Any]],
    chapters: List[Dict[str, Any]],
    style_profile: Dict[str, Any] | None,
    forbidden_phrases: List[Dict[str, Any]],
) -> tuple[str, List[ContextPackItem]]:
    lines: List[str] = ["# 本次 AI 任务上下文包\n"]
    items: List[ContextPackItem] = []

    chapter_no = task.get("relatedChapterNo") or task.get("chapterNo") or 0

    task_section = (
        f"## 一、任务说明\n"
        f"- 项目：{project.get('name', '')}\n"
        f"- 章节：第 {chapter_no} 章\n"
        f"- 任务类型：{task.get('taskType', '')}\n"
        f"- 本章目标：{task.get('title', '')} - {task.get('description', '')}\n"
    )
    lines.append(task_section)
    items.append(_item("task", "本章任务", task_section.strip(), 10))

    lines.append("## 二、小说最高规则\n")
    locked = [b for b in bible if b.get("isLocked") or b.get("priority", 0) >= 8]
    if not locked:
        locked = bible[:5]
    for b in locked:
        text = f"### {b.get('sectionType', '')}：{b.get('title', '')}\n{b.get('content', '')}\n"
        lines.append(text)
        items.append(
            _item("bible", b.get("title", ""), b.get("content", ""), b.get("priority", 0))
        )

    state_section = (
        f"## 三、当前剧情状态\n"
        f"- 当前总字数：{project.get('currentWords', 0)}\n"
        f"- 目标字数：{project.get('targetWords', 0)}\n"
    )
    lines.append(state_section)
    items.append(_item("current_state", "当前剧情状态", state_section.strip(), 5))

    lines.append("## 四、相关角色状态\n")
    for c in characters[:10]:
        cs = c.get("latestState") or {}
        text = (
            f"### {c.get('name', '')}\n"
            f"- 位置：{cs.get('currentLocation', '')}\n"
            f"- 身体：{cs.get('physicalState', '')}\n"
            f"- 心理：{cs.get('mentalState', '')}\n"
            f"- 已知：{cs.get('knownInformation', '')}\n"
            f"- 目标：{cs.get('currentGoal', '')}\n"
        )
        lines.append(text)
        items.append(_item("character_state", c.get("name", ""), text.strip(), 5))

    lines.append("## 五、相关伏笔\n")
    active = [f for f in foreshadowings if f.get("currentStatus") not in ("已回收", "废弃")]
    for f in active[:15]:
        text = (
            f"### {f.get('code', '')} {f.get('title', '')}\n"
            f"- 状态：{f.get('currentStatus', '')}\n"
            f"- 预计回收：{f.get('expectedPayoffChapterNo', '')}\n"
            f"- 备注：{f.get('notes', '')}\n"
        )
        lines.append(text)
        items.append(
            _item(
                "foreshadowing",
                f"{f.get('code', '')} {f.get('title', '')}",
                text.strip(),
                5,
            )
        )

    lines.append("## 六、相关剧情线\n")
    for pt in plot_threads[:10]:
        text = (
            f"### {pt.get('code', '')} {pt.get('title', '')}\n"
            f"- 类型：{pt.get('threadType', '')}\n"
            f"- 状态：{pt.get('currentStatus', '')}\n"
            f"- 描述：{pt.get('description', '')}\n"
        )
        lines.append(text)
        items.append(_item("plot_thread", pt.get("title", ""), text.strip(), 4))

    lines.append("## 七、最近章节摘要\n")
    recent = sorted(chapters, key=lambda x: x.get("chapterNo", 0), reverse=True)[:3]
    for ch in recent:
        text = (
            f"### 第 {ch.get('chapterNo', '')} 章 {ch.get('title', '')}\n"
            f"{ch.get('summary') or (ch.get('content', '')[:300])}\n"
        )
        lines.append(text)
        items.append(
            _item("recent_summary", f"第 {ch.get('chapterNo', '')} 章", text.strip(), 3)
        )

    hist = "## 八、相关历史片段\n（MVP 暂不自动检索）\n"
    lines.append(hist)
    items.append(_item("history_chunk", "相关历史片段", hist.strip(), 1))

    lines.append("## 九、禁止事项\n")
    fp_texts = [
        f"- {p.get('phrase')}（{p.get('severity', '')}）：{p.get('replacementStrategy', '')}"
        for p in forbidden_phrases
        if p.get("enabled", True)
    ]
    if style_profile:
        fp_texts.insert(0, f"- 文风画像：{style_profile.get('description', '')}")
    if not fp_texts:
        fp_texts.append("- 无特殊禁用词")
    forbid_section = "\n".join(fp_texts) + "\n"
    lines.append(forbid_section)
    items.append(_item("forbidden_rule", "禁止事项", forbid_section.strip(), 9))

    out = "## 十、输出要求\n请输出：1）本章章节计划；2）本章正文；3）Chapter Commit JSON。\n"
    lines.append(out)
    items.append(_item("output_schema", "输出要求", out.strip(), 10))

    content = "\n".join(lines)
    return content, items


async def handle_generate_context_pack(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取上下文包与项目数据")
    pack_id = job.payload.get("contextPackId") or job.payload.get("packId")
    pack = await backend.get_context_pack(pack_id)
    project_id = pack["projectId"]
    task_id = pack.get("taskId")
    chapter_no = pack.get("chapterNo")

    results = await asyncio.gather(
        backend.get_project(project_id),
        backend.get_bible(project_id),
        backend.get_tasks(project_id),
        backend.get_characters(project_id),
        backend.get_foreshadowings(project_id),
        backend.get_plot_threads(project_id),
        backend.get_chapters(project_id),
        backend.get_style_profile(project_id),
        backend.get_forbidden_phrases(project_id),
        return_exceptions=True,
    )
    project = results[0] if not isinstance(results[0], Exception) else {}
    bible = results[1] if not isinstance(results[1], Exception) else []
    task_list = results[2] if not isinstance(results[2], Exception) else []
    characters = results[3] if not isinstance(results[3], Exception) else []
    foreshadowings = results[4] if not isinstance(results[4], Exception) else []
    plot_threads = results[5] if not isinstance(results[5], Exception) else []
    chapters = results[6] if not isinstance(results[6], Exception) else []
    style_profile = results[7] if not isinstance(results[7], Exception) else None
    forbidden_phrases = results[8] if not isinstance(results[8], Exception) else []

    task = next(
        (t for t in task_list if t.get("id") == task_id),
        {"taskType": "write_chapter", "title": "", "description": ""},
    )
    if chapter_no:
        task["relatedChapterNo"] = chapter_no

    await _update_step(redis_client, job.jobId, "assemble", "装配上下文包")
    content, items = _build_context_pack(
        project,
        task,
        bible,
        characters,
        foreshadowings,
        plot_threads,
        chapters,
        style_profile,
        forbidden_phrases,
    )
    token_estimate = estimate_tokens(content)

    try:
        await backend.create_context_pack_items(pack_id, [i.model_dump() for i in items])
        await backend.update_context_pack(
            pack_id,
            {"content": content, "tokenEstimate": token_estimate, "status": "ready"},
        )
    except Exception as e:
        logger.warning("Update context pack backend failed: %s", e)

    await _update_step(redis_client, job.jobId, "done", f"上下文包装配完成，{len(items)} 项")
    return {
        "contextPackId": pack_id,
        "tokenEstimate": token_estimate,
        "status": "ready",
        "itemCount": len(items),
    }


async def handle_generate_chapter_content(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取上下文包")
    context_pack_id = job.payload["contextPackId"]
    chapter_no = job.payload.get("chapterNo")
    version_id = job.payload.get("versionId")

    pack = await backend.get_context_pack(context_pack_id)
    context = pack.get("content") or ""
    if not context:
        context = "（上下文包为空）"

    await _update_step(redis_client, job.jobId, "generate", "AI 生成章节正文")
    system_prompt = CHAPTER_SYSTEM_PROMPT.format(chapter_commit_schema=CHAPTER_COMMIT_SCHEMA)
    user_prompt = CHAPTER_USER_PROMPT.format(context_pack=context)
    text = await llm_client.chat(
        [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
        json_mode=True,
        temperature=0.7,
    )

    await _update_step(redis_client, job.jobId, "parse", "解析生成结果")
    data = parse_json(text)
    content = data.get("content", "")
    plan = data.get("plan", "")
    commit_data = data.get("commit")
    commit = None
    if commit_data:
        if chapter_no and not commit_data.get("chapterNo"):
            commit_data["chapterNo"] = chapter_no
        commit = ChapterCommit.model_validate(commit_data)

    if version_id:
        try:
            await backend.update_chapter_version(
                version_id,
                {"content": content, "versionType": "draft", "changeSummary": plan},
            )
        except Exception as e:
            logger.warning("Update chapter version failed: %s", e)

    chapter_id = job.payload.get("chapterId")
    await _update_step(redis_client, job.jobId, "done", "章节正文生成完成")
    result: Dict[str, Any] = {
        "chapterId": chapter_id,
        "versionId": version_id,
        "content": content,
        "plan": plan,
        "wordCount": len(content),
    }
    if commit:
        result["commit"] = commit.model_dump()
    return result


async def handle_extract_commit(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取章节版本")
    chapter_id = job.payload["chapterId"]
    version_id = job.payload["versionId"]
    project_id = job.payload.get("projectId")

    version = await backend.get_chapter_version(version_id)
    content = version.get("content") or ""
    chapter_no = version.get("chapterNo") or job.payload.get("chapterNo")

    await _update_step(redis_client, job.jobId, "extract", "抽取 Chapter Commit")
    commit = await extract_commit(llm_client, content, chapter_no)

    try:
        resp = await backend.create_chapter_commit(
            {
                "projectId": project_id,
                "chapterId": chapter_id,
                "versionId": version_id,
                "commitJson": commit.model_dump(),
            }
        )
        return {
            "commitId": resp.get("id"),
            "status": resp.get("status", "pending"),
            "commit": commit.model_dump(),
        }
    except Exception as e:
        logger.warning("Create chapter commit backend failed: %s", e)
        return {"commit": commit.model_dump()}


async def handle_quality_review(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取章节版本")
    version_id = job.payload["versionId"]
    version = await backend.get_chapter_version(version_id)
    content = version.get("content") or ""

    await _update_step(redis_client, job.jobId, "review", "质量审稿")
    review = await review_quality(llm_client, content, "")
    issues = [i.model_dump() for i in review.issues]

    await _update_step(
        redis_client,
        job.jobId,
        "done",
        f"质量审稿完成，评分 {review.score}",
    )
    return {
        "score": review.score,
        "summary": review.summary,
        "issues": issues,
        "issueCount": len(issues),
    }


async def handle_deai_review(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取章节版本")
    version_id = job.payload["versionId"]
    project_id = job.payload.get("projectId")
    version = await backend.get_chapter_version(version_id)
    content = version.get("content") or ""

    style = ""
    if project_id:
        try:
            sp = await backend.get_style_profile(project_id)
            style = sp.get("description", "") if sp else ""
        except Exception:
            pass

    await _update_step(redis_client, job.jobId, "review", "去 AI 化检测")
    review = await review_deai(llm_client, content, style)
    issues = [i.model_dump() for i in review.issues]

    await _update_step(
        redis_client,
        job.jobId,
        "done",
        f"去 AI 化检测完成，AI 味 {review.aiFlavorScore}",
    )
    return {
        "aiFlavorScore": review.aiFlavorScore,
        "summary": review.summary,
        "scores": review.scores.model_dump(),
        "issues": issues,
        "issueCount": len(issues),
    }


async def handle_build_embedding(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取待 embedding 文本")
    text = job.payload.get("text") or ""
    project_id = job.payload.get("projectId")
    target_type = job.payload.get("targetType")
    target_id = job.payload.get("targetId")

    if not text and job.payload.get("chapterId"):
        ch = await backend.get_chapter(job.payload["chapterId"])
        text = ch.get("content") or ""

    await _update_step(redis_client, job.jobId, "summarize", "生成摘要")
    summary = await build_summary(llm_client, text)

    await _update_step(redis_client, job.jobId, "embed", "生成 Embedding")
    embeddings = await build_embedding(llm_client, text)
    vector = embeddings[0] if embeddings else [0.0] * 1536

    try:
        resp = await backend.create_embedding(
            {
                "projectId": project_id,
                "targetType": target_type,
                "targetId": target_id,
                "chunkText": text,
                "embedding": vector,
                "metadata": {"summary": summary},
            }
        )
        return {"embeddingId": resp.get("id"), "summary": summary}
    except Exception as e:
        logger.warning("Create embedding backend failed: %s", e)
        return {"summary": summary, "embedding": vector}


async def handle_generate_summary(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> Dict[str, Any]:
    await _update_step(redis_client, job.jobId, "fetch", "读取章节文本")
    text = job.payload.get("text") or ""
    chapter_id = job.payload.get("chapterId")
    if not text and chapter_id:
        ch = await backend.get_chapter(chapter_id)
        text = ch.get("content") or ""

    await _update_step(redis_client, job.jobId, "summarize", "生成摘要")
    summary = await build_summary(llm_client, text)

    if chapter_id:
        try:
            await backend.update_chapter(chapter_id, {"summary": summary})
        except Exception as e:
            logger.warning("Update chapter summary failed: %s", e)

    await _update_step(redis_client, job.jobId, "done", "摘要生成完成")
    return {"summary": summary}


async def process_job(
    job: Job,
    llm_client: LLMClient,
    backend: BackendClient,
    redis_client: redis.Redis,
) -> None:
    await _update_step(redis_client, job.jobId, "start", "任务开始")
    status = get_job_status(redis_client, job.jobId)
    result = None
    try:
        if job.type == "GENERATE_CONTEXT_PACK":
            result = await handle_generate_context_pack(
                job, llm_client, backend, redis_client
            )
        elif job.type == "GENERATE_CHAPTER_CONTENT":
            result = await handle_generate_chapter_content(
                job, llm_client, backend, redis_client
            )
        elif job.type == "EXTRACT_CHAPTER_COMMIT":
            result = await handle_extract_commit(job, llm_client, backend, redis_client)
        elif job.type == "QUALITY_REVIEW_CHAPTER":
            result = await handle_quality_review(job, llm_client, backend, redis_client)
        elif job.type == "DEAI_REVIEW_CHAPTER":
            result = await handle_deai_review(job, llm_client, backend, redis_client)
        elif job.type == "BUILD_EMBEDDING":
            result = await handle_build_embedding(job, llm_client, backend, redis_client)
        elif job.type == "GENERATE_SUMMARY":
            result = await handle_generate_summary(job, llm_client, backend, redis_client)
        else:
            raise ValueError(f"未知任务类型: {job.type}")

        status.status = "success"
        status.step = "done"
        status.message = "任务完成"
        status.result = result
    except Exception as e:
        logger.exception("Job %s failed", job.jobId)
        status.status = "failed"
        status.step = "error"
        status.message = str(e)
        status.error = str(e)

    set_job_status(redis_client, status)
    try:
        result_type = _job_result_type(job.type)
        callback_payload = {
            "status": status.status,
            "resultType": result_type,
            "payload": status.result,
            "error": status.error,
        }
        await backend.submit_job_result(job.jobId, callback_payload)
    except Exception as e:
        logger.warning("Callback to backend failed: %s", e)


def _pop_job(redis_client: redis.Redis):
    while not stop_event.is_set():
        try:
            item = redis_client.blpop(settings.REDIS_QUEUE_KEY, timeout=2)
            if item:
                return item
        except redis.exceptions.TimeoutError:
            pass
        except Exception as e:
            logger.warning("Redis pop error: %s", e)
    return None


def _fetch_job(redis_client: redis.Redis, job_id: str) -> Job | None:
    key = f"{settings.REDIS_JOB_KEY_PREFIX}{job_id}"
    data = redis_client.hgetall(key)
    if not data:
        return None
    payload = data.get("payload", "{}")
    try:
        payload_dict = json.loads(payload)
    except Exception:
        payload_dict = {}
    return Job(
        jobId=job_id,
        type=data.get("type", ""),
        payload=payload_dict,
    )


async def worker_loop(
    redis_client: redis.Redis,
    llm_client: LLMClient,
    backend: BackendClient,
) -> None:
    logger.info("AI Worker started, waiting for jobs on %s", settings.REDIS_QUEUE_KEY)
    while not stop_event.is_set():
        try:
            item = await asyncio.to_thread(_pop_job, redis_client)
            if item is None:
                continue
            _, job_id = item
            job = _fetch_job(redis_client, job_id)
            if job is None:
                logger.warning("Job %s not found in redis", job_id)
                continue
            await process_job(job, llm_client, backend, redis_client)
        except Exception:
            logger.exception("Worker loop error")
