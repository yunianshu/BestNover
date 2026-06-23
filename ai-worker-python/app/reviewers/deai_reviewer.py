from app.llm.client import LLMClient
from app.models import DeAiReview
from app.prompts.deai import DEAI_REVIEW_PROMPT
from app.utils import parse_json


async def review_deai(
    llm_client: LLMClient, chapter_content: str, style_profile: str = ""
) -> DeAiReview:
    prompt = DEAI_REVIEW_PROMPT.format(
        chapter_content=chapter_content,
        style_profile=style_profile or "未配置",
    )
    text = await llm_client.chat(
        [
            {"role": "system", "content": "你是小说文本编辑，负责检测 AI 味。"},
            {"role": "user", "content": prompt},
        ],
        json_mode=True,
        temperature=0.3,
    )
    data = parse_json(text)
    # 若模型未返回 aiFlavorScore，用子分平均值推算，增强健壮性
    if data.get("aiFlavorScore") is None and isinstance(data.get("scores"), dict):
        scores = data["scores"]
        vals = []
        for k in ("clicheScore", "explanationScore", "rhythmScore", "dialogueScore", "emotionScore"):
            v = scores.get(k)
            if isinstance(v, (int, float)):
                vals.append(int(v))
        if vals:
            data["aiFlavorScore"] = int(round(sum(vals) / len(vals)))
    return DeAiReview.model_validate(data)
