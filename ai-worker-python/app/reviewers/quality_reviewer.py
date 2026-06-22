from app.llm.client import LLMClient
from app.models import QualityReview
from app.prompts.quality import QUALITY_REVIEW_PROMPT
from app.utils import parse_json


async def review_quality(
    llm_client: LLMClient, chapter_content: str, context: str = ""
) -> QualityReview:
    prompt = QUALITY_REVIEW_PROMPT.format(
        chapter_content=chapter_content, context=context or "无"
    )
    text = await llm_client.chat(
        [
            {"role": "system", "content": "你是小说审稿编辑。"},
            {"role": "user", "content": prompt},
        ],
        json_mode=True,
        temperature=0.3,
    )
    data = parse_json(text)
    return QualityReview.model_validate(data)
