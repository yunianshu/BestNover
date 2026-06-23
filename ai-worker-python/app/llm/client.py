import asyncio
import json
import logging

from openai import AsyncOpenAI

from app.config import settings

logger = logging.getLogger(__name__)


class LLMClient:
    def __init__(self, cfg=None):
        cfg = cfg or settings
        self.update_config(cfg)

    def update_config(self, cfg):
        self.provider = (cfg.LLM_PROVIDER or "openai").lower()
        self.model = cfg.LLM_MODEL
        self.embedding_model = cfg.EMBEDDING_MODEL
        self.max_retries = cfg.MAX_RETRIES
        self.llm_timeout = float(getattr(cfg, "HTTP_TIMEOUT", 240))
        self._openai_client = None
        self._anthropic_client = None

        if self.provider == "anthropic":
            try:
                from anthropic import AsyncAnthropic
                import httpx
                llm_timeout = float(getattr(cfg, "HTTP_TIMEOUT", 240))
                kwargs = {
                    "api_key": cfg.LLM_API_KEY,
                    # 禁用 SDK 内部自动重试，由外层循环控制
                    "max_retries": 0,
                    # 使用自定义 HTTP 客户端并设置总超时
                    "http_client": httpx.AsyncClient(
                        timeout=httpx.Timeout(llm_timeout, connect=30.0),
                        limits=httpx.Limits(max_connections=20, max_keepalive_connections=10),
                    ),
                }
                if cfg.LLM_BASE_URL:
                    kwargs["base_url"] = cfg.LLM_BASE_URL
                self._anthropic_client = AsyncAnthropic(**kwargs)
            except Exception as e:
                logger.error("Failed to init Anthropic client: %s", e)
        else:
            self._openai_client = AsyncOpenAI(api_key=cfg.LLM_API_KEY, base_url=cfg.LLM_BASE_URL)

    async def chat(
        self,
        messages,
        json_mode: bool = False,
        temperature: float = 0.7,
        max_tokens: int | None = None,
    ) -> str:
        if self.provider == "anthropic":
            return await self._anthropic_chat(messages, json_mode=json_mode, temperature=temperature, max_tokens=max_tokens)
        return await self._openai_chat(messages, json_mode=json_mode, temperature=temperature, max_tokens=max_tokens)

    async def _openai_chat(self, messages, json_mode: bool, temperature: float, max_tokens: int | None) -> str:
        kwargs = {
            "model": self.model,
            "messages": messages,
            "temperature": temperature,
        }
        if json_mode:
            kwargs["response_format"] = {"type": "json_object"}
        if max_tokens:
            kwargs["max_tokens"] = max_tokens

        last_err = None
        for attempt in range(self.max_retries + 1):
            try:
                resp = await self._openai_client.chat.completions.create(**kwargs)
                return resp.choices[0].message.content
            except Exception as e:
                last_err = e
                logger.warning("OpenAI chat attempt %d failed: %s", attempt + 1, e)
                if attempt < self.max_retries:
                    await asyncio.sleep(1 * (attempt + 1))
        raise last_err

    async def _anthropic_chat(self, messages, json_mode: bool, temperature: float, max_tokens: int | None) -> str:
        system = ""
        user_messages = []
        for m in messages:
            if m.get("role") == "system":
                system = m.get("content", "")
            else:
                user_messages.append(m)

        if not user_messages:
            user_messages = [{"role": "user", "content": "你好"}]

        last_err = None
        for attempt in range(self.max_retries + 1):
            try:
                kwargs = {
                    "model": self.model,
                    "messages": user_messages,
                    "temperature": temperature,
                    "max_tokens": max_tokens if max_tokens else 4096,
                }
                if system:
                    kwargs["system"] = system
                if json_mode:
                    kwargs["system"] = (kwargs.get("system", "") + "\n请只返回合法 JSON，不要包含任何额外说明。").strip()

                llm_timeout = getattr(self, "llm_timeout", 240.0)
                try:
                    resp = await asyncio.wait_for(
                        self._anthropic_client.messages.create(**kwargs),
                        timeout=llm_timeout,
                    )
                except asyncio.TimeoutError as te:
                    raise RuntimeError(f"LLM 请求超时（{int(llm_timeout)} 秒）") from te
                text = "\n".join([block.text for block in resp.content if getattr(block, "type", None) == "text"])
                # 保留原始文本，由调用方使用 parse_json 做健壮解析
                return text
            except Exception as e:
                last_err = e
                logger.warning("Anthropic chat attempt %d failed: %s", attempt + 1, e)
                if attempt < self.max_retries:
                    await asyncio.sleep(2 * (attempt + 1))
        raise last_err

    async def embed(self, texts):
        if isinstance(texts, str):
            texts = [texts]
        if self.provider == "anthropic":
            # Anthropic doesn't provide embeddings; return zero vectors as fallback
            dim = 1536
            return [[0.0] * dim for _ in texts]
        try:
            resp = await self._openai_client.embeddings.create(
                model=self.embedding_model, input=texts
            )
            return [d.embedding for d in resp.data]
        except Exception as e:
            logger.error("Embedding failed: %s", e)
            dim = 1536
            return [[0.0] * dim for _ in texts]
