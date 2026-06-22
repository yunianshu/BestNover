"""Local AI server discovery and model listing."""

import asyncio
import logging

import httpx

logger = logging.getLogger(__name__)

LOCAL_PRESETS = {
    "ollama": {
        "name": "Ollama",
        "baseUrl": "http://localhost:11434/v1",
        "fallbackBaseUrl": "http://host.docker.internal:11434/v1",
        "modelsUrl": "http://localhost:11434/api/tags",
        "fallbackModelsUrl": "http://host.docker.internal:11434/api/tags",
        "apiKey": "ollama",
        "modelKey": "model",
        "nameKey": "name",
    },
    "lmstudio": {
        "name": "LM Studio",
        "baseUrl": "http://localhost:1234/v1",
        "fallbackBaseUrl": "http://host.docker.internal:1234/v1",
        "modelsUrl": "http://localhost:1234/v1/models",
        "fallbackModelsUrl": "http://host.docker.internal:1234/v1/models",
        "apiKey": "lm-studio",
        "modelKey": "id",
        "nameKey": "id",
    },
    "localai": {
        "name": "LocalAI",
        "baseUrl": "http://localhost:8080/v1",
        "fallbackBaseUrl": "http://host.docker.internal:8080/v1",
        "modelsUrl": "http://localhost:8080/v1/models",
        "fallbackModelsUrl": "http://host.docker.internal:8080/v1/models",
        "apiKey": "localai",
        "modelKey": "id",
        "nameKey": "id",
    },
}


async def _fetch_json(client: httpx.AsyncClient, url: str, timeout: float = 3.0):
    try:
        resp = await client.get(url, timeout=timeout)
        resp.raise_for_status()
        return resp.json()
    except Exception as e:
        logger.debug("Failed to fetch %s: %s", url, e)
        return None


async def discover_local_models() -> dict:
    """Probe known local AI servers and return available presets/models."""
    results = {}
    async with httpx.AsyncClient() as client:
        for key, preset in LOCAL_PRESETS.items():
            urls = [preset["modelsUrl"]]
            if preset.get("fallbackModelsUrl"):
                urls.append(preset["fallbackModelsUrl"])

            data = None
            used_base_url = preset["baseUrl"]
            for url in urls:
                data = await _fetch_json(client, url)
                if data:
                    if url == preset.get("fallbackModelsUrl"):
                        used_base_url = preset.get("fallbackBaseUrl", preset["baseUrl"])
                    break

            models = []
            available = data is not None
            if data:
                if key == "ollama":
                    for m in data.get("models", []):
                        name = m.get("name", "")
                        models.append({"id": name, "name": name})
                else:
                    for m in data.get("data", data.get("models", [])):
                        if isinstance(m, dict):
                            model_id = m.get(preset["modelKey"], "")
                            model_name = m.get(preset["nameKey"], model_id)
                            models.append({"id": model_id, "name": model_name})

            results[key] = {
                "name": preset["name"],
                "baseUrl": used_base_url,
                "available": available,
                "models": models,
                "defaultModel": models[0]["id"] if models else "",
            }
    return results


def get_preset(name: str) -> dict | None:
    return LOCAL_PRESETS.get(name)
