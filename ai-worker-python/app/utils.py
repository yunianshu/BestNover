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
    try:
        return json.loads(text)
    except Exception:
        pass
    extracted = _extract_balanced_json(text)
    if extracted:
        try:
            return json.loads(extracted)
        except Exception:
            pass
    raise ValueError(f"无法解析 JSON: {text[:500]}")


def estimate_tokens(text: str) -> int:
    return max(1, int(len(text) * 0.5))
