from app.llm.client import LLMClient

SUMMARY_PROMPT = """请为下面小说章节生成一段简短摘要（200字以内），只包含已经发生的事实，不要推测。

{text}
"""


async def build_summary(llm_client: LLMClient, text: str) -> str:
    prompt = SUMMARY_PROMPT.format(text=text)
    return await llm_client.chat(
        [
            {"role": "system", "content": "你是小说摘要生成器。"},
            {"role": "user", "content": prompt},
        ],
        json_mode=False,
        temperature=0.3,
    )


async def build_embedding(llm_client: LLMClient, text: str):
    return await llm_client.embed(text)
