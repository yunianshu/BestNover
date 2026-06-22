import json
import os


def _env(key: str, default: str = "") -> str:
    value = os.getenv(key)
    return value if value else default


class Settings:
    CONFIG_PATH: str = _env("WORKER_CONFIG_PATH", "/app/data/worker-config.json")

    BACKEND_BASE_URL: str = _env("BACKEND_BASE_URL", "http://localhost:8080")
    REDIS_HOST: str = _env("REDIS_HOST", "localhost")
    REDIS_PORT: int = int(_env("REDIS_PORT", "6379"))
    REDIS_DB: int = int(_env("REDIS_DB", "0"))
    REDIS_QUEUE_KEY: str = _env("REDIS_QUEUE_KEY", "novel:jobs:queue")
    REDIS_JOB_KEY_PREFIX: str = _env("REDIS_JOB_KEY_PREFIX", "novel:jobs:")

    LLM_PROVIDER: str = _env("LLM_PROVIDER", "openai")
    LLM_API_KEY: str = _env("LLM_API_KEY", "")
    LLM_BASE_URL: str = _env("LLM_BASE_URL", "https://api.openai.com/v1")
    LLM_MODEL: str = _env("LLM_MODEL", "gpt-4o-mini")
    EMBEDDING_MODEL: str = _env(
        "EMBEDDING_MODEL", _env("LLM_MODEL", "text-embedding-3-small")
    )

    HTTP_TIMEOUT: int = int(os.getenv("HTTP_TIMEOUT", "120"))
    LOG_LEVEL: str = os.getenv("LOG_LEVEL", "INFO")
    MAX_RETRIES: int = int(os.getenv("MAX_RETRIES", "2"))

    def __init__(self):
        self._load_runtime_config()

    def _load_runtime_config(self):
        try:
            if os.path.exists(self.CONFIG_PATH):
                with open(self.CONFIG_PATH, "r", encoding="utf-8") as f:
                    data = json.load(f)
                for key, value in data.items():
                    if hasattr(self, key) and value is not None:
                        # Convert types to match class annotations where possible
                        current = getattr(self, key)
                        if isinstance(current, int):
                            value = int(value)
                        setattr(self, key, value)
        except Exception:
            pass

    def update_llm_config(self, provider: str | None = None, api_key: str | None = None, base_url: str | None = None, model: str | None = None, embedding_model: str | None = None):
        if provider is not None and provider.strip():
            self.LLM_PROVIDER = provider.strip().lower()
        if api_key is not None and api_key.strip():
            self.LLM_API_KEY = api_key.strip()
        if base_url is not None and base_url.strip():
            self.LLM_BASE_URL = base_url.strip()
        if model is not None and model.strip():
            self.LLM_MODEL = model.strip()
        if embedding_model is not None and embedding_model.strip():
            self.EMBEDDING_MODEL = embedding_model.strip()
        self._save_runtime_config()

    def _save_runtime_config(self):
        try:
            os.makedirs(os.path.dirname(self.CONFIG_PATH), exist_ok=True)
            data = {
                "LLM_PROVIDER": self.LLM_PROVIDER,
                "LLM_API_KEY": self.LLM_API_KEY,
                "LLM_BASE_URL": self.LLM_BASE_URL,
                "LLM_MODEL": self.LLM_MODEL,
                "EMBEDDING_MODEL": self.EMBEDDING_MODEL,
            }
            with open(self.CONFIG_PATH, "w", encoding="utf-8") as f:
                json.dump(data, f, ensure_ascii=False, indent=2)
        except Exception as e:
            import logging
            logging.getLogger(__name__).warning("Failed to save runtime config: %s", e)

    def to_llm_dict(self):
        return {
            "provider": self.LLM_PROVIDER,
            "api_key": self.LLM_API_KEY,
            "base_url": self.LLM_BASE_URL,
            "model": self.LLM_MODEL,
            "embedding_model": self.EMBEDDING_MODEL,
        }


settings = Settings()
