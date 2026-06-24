import json
import re
from typing import Any


def _extract_balanced_json(text: str) -> str | None:
    """从文本中提取最外层平衡的 JSON 对象（支持 {} 与 []）。"""
    for start in range(len(text)):
        ch = text[start]
        if ch in "{[":
            stack = []
            in_string = False
            escape = False
            for i in range(start, len(text)):
                c = text[i]
                if in_string:
                    if escape:
                        escape = False
                    elif c == "\\":
                        escape = True
                    elif c == '"':
                        in_string = False
                    continue
                if c == '"':
                    in_string = True
                    continue
                if c in "{[":
                    stack.append(c)
                elif c in "}]":
                    if not stack:
                        break
                    opener = stack.pop()
                    if (opener == "{" and c != "}") or (opener == "[" and c != "]"):
                        break
                    if not stack:
                        return text[start : i + 1]
    return None


def parse_json(text: str) -> Any:
    text = text.strip()
    # 去除可能的 markdown 代码块标记
    if text.startswith("```"):
        text = re.sub(r"^```(?:json)?\s*", "", text)
        text = re.sub(r"\s*```$", "", text)
        text = text.strip()

    def _coerce(value: Any) -> Any:
        """章节写作期望 JSON 对象(dict)。LLM 偶尔返回数组(如 [{...}])，
        此时取第一个元素；若仍是数组则抛错触发上层重试。"""
        if isinstance(value, list):
            if len(value) == 1 and isinstance(value[0], dict):
                return value[0]
            raise ValueError(f"LLM 返回了 JSON 数组而非对象，无法解析为章节: {str(value)[:200]}")
        return value

    try:
        return _coerce(json.loads(text))
    except Exception:
        pass
    extracted = _extract_balanced_json(text)
    if extracted:
        try:
            return _coerce(json.loads(extracted))
        except Exception:
            pass
    raise ValueError(f"无法解析 JSON: {text[:500]}")


def estimate_tokens(text: str) -> int:
    return max(1, int(len(text) * 0.5))
