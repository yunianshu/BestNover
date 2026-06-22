"""Discover external AI configurations from environment variables and IDE settings files."""

import json
import logging
import os
from pathlib import Path
from typing import Any

logger = logging.getLogger(__name__)

CONFIG_PATHS = {
    "claude": ["~/.claude/settings.json", "~/.claude/settings.local.json"],
    "cursor": ["~/.cursor/settings.json", "~/.cursor/settings.local.json"],
}

PROVIDERS = {
    "claude": {
        "name": "Claude (Anthropic)",
        "provider": "anthropic",
        "apiKeyEnv": ["ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN"],
        "baseUrlEnv": ["ANTHROPIC_BASE_URL"],
        "modelEnv": ["ANTHROPIC_MODEL"],
        "defaultModel": "claude-3-5-sonnet-20241022",
        "defaultBaseUrl": "https://api.anthropic.com",
    },
    "codex": {
        "name": "OpenAI / Codex",
        "provider": "openai",
        "apiKeyEnv": ["OPENAI_API_KEY"],
        "baseUrlEnv": ["OPENAI_BASE_URL"],
        "modelEnv": ["OPENAI_MODEL"],
        "defaultModel": "gpt-4o",
        "defaultBaseUrl": "https://api.openai.com/v1",
    },
}


def _expand(path: str) -> Path:
    return Path(path).expanduser()


def _read_json_file(path: Path) -> dict:
    try:
        if path.exists():
            with open(path, "r", encoding="utf-8") as f:
                return json.load(f)
    except Exception as e:
        logger.debug("Failed to read %s: %s", path, e)
    return {}


def _first_env(names: list[str]) -> str:
    for name in names:
        value = os.getenv(name)
        if value:
            return value
    return ""


def _extract_from_claude_settings(data: dict) -> dict:
    env = data.get("env", {})
    result = {}
    if "ANTHROPIC_AUTH_TOKEN" in env or "ANTHROPIC_API_KEY" in env:
        result["claude"] = {
            "provider": "anthropic",
            "apiKey": env.get("ANTHROPIC_AUTH_TOKEN") or env.get("ANTHROPIC_API_KEY"),
            "baseUrl": env.get("ANTHROPIC_BASE_URL", PROVIDERS["claude"]["defaultBaseUrl"]),
            "model": env.get("ANTHROPIC_MODEL") or data.get("model") or PROVIDERS["claude"]["defaultModel"],
            "source": "~/.claude/settings.json",
        }
    if "OPENAI_API_KEY" in env:
        result["codex"] = {
            "provider": "openai",
            "apiKey": env.get("OPENAI_API_KEY"),
            "baseUrl": env.get("OPENAI_BASE_URL", PROVIDERS["codex"]["defaultBaseUrl"]),
            "model": env.get("OPENAI_MODEL") or PROVIDERS["codex"]["defaultModel"],
            "source": "~/.claude/settings.json",
        }
    return result


def _extract_from_cursor_settings(data: dict) -> dict:
    result = {}
    # Cursor settings format may vary; try common keys
    env = data.get("env", {})
    if "ANTHROPIC_API_KEY" in env or "ANTHROPIC_AUTH_TOKEN" in env:
        result["claude"] = {
            "provider": "anthropic",
            "apiKey": env.get("ANTHROPIC_AUTH_TOKEN") or env.get("ANTHROPIC_API_KEY"),
            "baseUrl": env.get("ANTHROPIC_BASE_URL", PROVIDERS["claude"]["defaultBaseUrl"]),
            "model": env.get("ANTHROPIC_MODEL") or PROVIDERS["claude"]["defaultModel"],
            "source": "~/.cursor/settings.json",
        }
    if "OPENAI_API_KEY" in env:
        result["codex"] = {
            "provider": "openai",
            "apiKey": env.get("OPENAI_API_KEY"),
            "baseUrl": env.get("OPENAI_BASE_URL", PROVIDERS["codex"]["defaultBaseUrl"]),
            "model": env.get("OPENAI_MODEL") or PROVIDERS["codex"]["defaultModel"],
            "source": "~/.cursor/settings.json",
        }
    return result


def discover_external_configs() -> dict[str, Any]:
    """Discover Claude/Codex/OpenAI configs from env vars and IDE settings files."""
    results = {}

    # 1. Read IDE settings files
    for app, paths in CONFIG_PATHS.items():
        for path in paths:
            data = _read_json_file(_expand(path))
            if not data:
                continue
            if app == "claude":
                found = _extract_from_claude_settings(data)
            else:
                found = _extract_from_cursor_settings(data)
            for key, value in found.items():
                if key not in results:
                    results[key] = value

    # 2. Fallback to environment variables
    for key, meta in PROVIDERS.items():
        if key in results:
            continue
        api_key = _first_env(meta["apiKeyEnv"])
        if api_key:
            base_url = _first_env(meta["baseUrlEnv"]) or meta["defaultBaseUrl"]
            model = _first_env(meta["modelEnv"]) or meta["defaultModel"]
            results[key] = {
                "provider": meta["provider"],
                "apiKey": api_key,
                "baseUrl": base_url,
                "model": model,
                "source": "environment variables",
            }

    # Mask API keys before returning
    for value in results.values():
        api_key = value.pop("apiKey", "")
        value["apiKeySet"] = bool(api_key)
        if api_key:
            value["apiKeyMasked"] = _mask_key(api_key)

    return results


def _mask_key(key: str) -> str:
    if len(key) <= 8:
        return "***"
    return key[:4] + "..." + key[-4:]
