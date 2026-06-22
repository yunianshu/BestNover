import logging

from app.llm.client import LLMClient
from app.models import ChapterCommit
from app.prompts.commit import CHAPTER_COMMIT_SCHEMA, COMMIT_EXTRACTION_PROMPT
from app.utils import parse_json

logger = logging.getLogger(__name__)


async def extract_commit(
    llm_client: LLMClient, chapter_content: str, chapter_no: int | None = None
) -> ChapterCommit:
    prompt = COMMIT_EXTRACTION_PROMPT.format(
        chapter_content=chapter_content,
        chapter_commit_schema=CHAPTER_COMMIT_SCHEMA,
    )
    text = await llm_client.chat(
        [
            {"role": "system", "content": "你是一个专业小说状态抽取器。"},
            {"role": "user", "content": prompt},
        ],
        json_mode=True,
        temperature=0.2,
    )
    data = parse_json(text)
    if chapter_no is not None and data.get("chapterNo") is None:
        data["chapterNo"] = chapter_no
    return ChapterCommit.model_validate(data)
