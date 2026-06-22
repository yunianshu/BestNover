"""正文 AI 味确定性检测。不耗 API。

移植自 Node/scripts/core/ai_flavor_detector.py，基于中文网文通病：
排比抒情、总结收尾、形容词堆砌、低段落方差、元叙述、告知而非展示等。

返回 ai_flavor_score（0-10，越高越自然）+ 定位到段落的问题清单。
"""

import json
import re
from pathlib import Path
from typing import Any

DEFAULT_LEXICON_PATH = Path(__file__).resolve().parent / "ai_flavor_lexicon.json"


def _load_lexicon() -> dict:
    try:
        if DEFAULT_LEXICON_PATH.exists():
            return json.loads(DEFAULT_LEXICON_PATH.read_text(encoding="utf-8"))
    except Exception:
        pass
    return {}


LEXICON = _load_lexicon()


def _split_paragraphs(text: str) -> list[str]:
    return [p.strip() for p in re.split(r"\n\s*\n", text) if p.strip()]


def _cjk_count(text: str) -> int:
    return sum(1 for c in text if "\u4e00" <= c <= "\u9fff")


def _count_per_kanji(text: str, hits: int) -> float:
    cjk = _cjk_count(text)
    return hits / (cjk / 1000) if cjk else 0.0


def _phrase_density(text: str, phrases: list[str]) -> tuple[int, float]:
    if not phrases:
        return 0, 0.0
    hits = sum(text.count(w) for w in phrases)
    return hits, _count_per_kanji(text, hits)


def _split_sentences(text: str) -> list[str]:
    parts = re.split(r"[。！？!?；;\n]+", text)
    return [s.strip() for s in parts if s.strip()]


def _detect_parallel(text: str) -> list[dict]:
    issues = []
    for pat in LEXICON.get("parallel_patterns", []):
        try:
            for m in re.finditer(pat, text):
                issues.append({
                    "type": "parallel_sentiment",
                    "severity": "major",
                    "evidence": m.group(0)[:60],
                    "suggestion": "打破排比工整，改为长短句交替 + 具体动作",
                })
        except re.error:
            continue
    return issues


def _detect_summary_ending(text: str) -> list[dict]:
    tail = text[-300:] if len(text) > 300 else text
    issues = []
    for phrase in LEXICON.get("summary_ending_phrases", []):
        if phrase in tail:
            issues.append({
                "type": "summary_ending",
                "severity": "major",
                "evidence": phrase,
                "suggestion": "章末禁止总结收尾，改为未决的威胁或未说出口的话",
            })
    return issues


def _detect_adjective_pileup(text: str) -> list[dict]:
    hits = sum(text.count(w) for w in LEXICON.get("adjective_pileup", []))
    density = _count_per_kanji(text, hits)
    if density >= 2.0:
        return [{
            "type": "adjective_pileup",
            "severity": "minor",
            "evidence": f"高频AI形容词密度 {density:.1f}/千字",
            "suggestion": "删除空泛形容词，替换为可感感官细节",
        }]
    return []


def _detect_meta(text: str) -> list[dict]:
    issues = []
    for phrase in LEXICON.get("meta_narration", []):
        if phrase in text:
            issues.append({
                "type": "meta_narration",
                "severity": "major",
                "evidence": phrase,
                "suggestion": "删除生成痕迹/元叙述",
            })
    return issues


def _detect_telling(text: str) -> list[dict]:
    hits = sum(text.count(v) for v in LEXICON.get("telling_verbs", []))
    density = _count_per_kanji(text, hits)
    if density >= 1.0:
        return [{
            "type": "telling_not_showing",
            "severity": "minor",
            "evidence": f"'感到/意识到'类告知密度 {density:.1f}/千字",
            "suggestion": "用动作和物象替代直接告知情绪",
        }]
    return []


def _detect_low_variance(text: str) -> list[dict]:
    paras = _split_paragraphs(text)
    if len(paras) < 6:
        return []
    lengths = [_cjk_count(p) for p in paras]
    mean = sum(lengths) / len(lengths) if lengths else 0
    if mean <= 0:
        return []
    var = sum((l - mean) ** 2 for l in lengths) / len(lengths)
    cv = (var ** 0.5) / mean
    if cv < 0.4:
        return [{
            "type": "low_variance",
            "severity": "minor",
            "evidence": f"段落长度变异系数 {cv:.2f}（过于工整）",
            "suggestion": "穿插1-2句短段落制造停顿，再用长段落铺陈",
        }]
    return []


def _detect_simile(text: str) -> list[dict]:
    words = LEXICON.get("simile_markers", [])
    hits, density = _phrase_density(text, words)
    if density >= 3.0:
        return [{
            "type": "simile_overuse",
            "severity": "minor",
            "evidence": f"比喻标记密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "精简比喻，优先用直接动作和具象细节，一章核心比喻不超过2-3个",
        }]
    return []


def _detect_micro_expressions(text: str) -> list[dict]:
    words = LEXICON.get("micro_expression_cliches", [])
    hits, density = _phrase_density(text, words)
    if density >= 0.8:
        return [{
            "type": "micro_expression_cliche",
            "severity": "minor",
            "evidence": f"套路化微表情/内心独白密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "删除'眼中闪过一丝/嘴角微微上扬/心中暗道'，用具体动作、对白或环境细节外化情绪",
        }]
    return []


def _detect_soft_adverbs(text: str) -> list[dict]:
    words = LEXICON.get("soft_adverbs", [])
    hits, density = _phrase_density(text, words)
    if density >= 3.5:
        return [{
            "type": "soft_adverb_overuse",
            "severity": "minor",
            "evidence": f"软调副词密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "删去冗余'缓缓/微微/默默'，让动词本身承担动作质感",
        }]
    return []


def _detect_reflexive(text: str) -> list[dict]:
    words = LEXICON.get("reflexive_cliches", [])
    hits, density = _phrase_density(text, words)
    if density >= 1.2:
        return [{
            "type": "reflexive_cliche",
            "severity": "minor",
            "evidence": f"反射性套路密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "减少'不由得/忍不住'，直接写动作或省略心理过渡",
        }]
    return []


def _detect_essay_connectives(text: str) -> list[dict]:
    words = LEXICON.get("essay_connectives", [])
    if not words:
        return []
    hits = sum(text.count(w) for w in words)
    if hits <= 0:
        return []
    sev = "major" if hits >= 3 else "minor"
    return [{
        "type": "essay_connective",
        "severity": sev,
        "evidence": f"议论文连接词 {hits} 处（小说正文应近乎为零）",
        "suggestion": "删除'毫无疑问/众所周知/总而言之/不得不说'等连接词，让叙事本身推进",
    }]


def _detect_temporal_fillers(text: str) -> list[dict]:
    words = LEXICON.get("temporal_fillers", [])
    hits, density = _phrase_density(text, words)
    if density >= 1.8:
        return [{
            "type": "temporal_filler",
            "severity": "minor",
            "evidence": f"时间填充词密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "减少'顿时/霎时间'，用动作节奏本身制造紧迫感",
        }]
    return []


def _detect_dash_overuse(text: str) -> list[dict]:
    dash = LEXICON.get("drama_dash", "——")
    hits = text.count(dash)
    density = _count_per_kanji(text, hits)
    if density >= 4.0:
        return [{
            "type": "dash_overuse",
            "severity": "minor",
            "evidence": f"破折号密度 {density:.1f}/千字（{hits}处）",
            "suggestion": "减少破折号停顿，改用短句或动作断句",
        }]
    return []


def _detect_sentence_uniformity(text: str) -> list[dict]:
    sents = _split_sentences(text)
    if len(sents) < 8:
        return []
    lengths = [_cjk_count(s) for s in sents]
    lengths = [l for l in lengths if l > 0]
    if len(lengths) < 8:
        return []
    mean = sum(lengths) / len(lengths)
    if mean <= 0:
        return []
    var = sum((l - mean) ** 2 for l in lengths) / len(lengths)
    cv = (var ** 0.5) / mean
    if cv < 0.40:
        return [{
            "type": "sentence_uniformity",
            "severity": "minor",
            "evidence": f"句长变异系数 {cv:.2f}（句子长度过于均匀）",
            "suggestion": "长短句交替：用1-3字的短句打断，再接长句铺陈，制造节奏起伏",
        }]
    return []


def _locate_paragraph(paras: list[str], evidence: str) -> str:
    if not evidence or not paras:
        return "未定位"
    for i, p in enumerate(paras, 1):
        if evidence[:20] in p:
            return f"第{i}段"
    return "未定位"


def detect_ai_flavor(text: str) -> dict[str, Any]:
    """检测 AI 味。返回 {ai_flavor_score, issues}。"""
    text = str(text or "")
    issues = (
        _detect_parallel(text)
        + _detect_summary_ending(text)
        + _detect_adjective_pileup(text)
        + _detect_meta(text)
        + _detect_telling(text)
        + _detect_low_variance(text)
        + _detect_simile(text)
        + _detect_micro_expressions(text)
        + _detect_soft_adverbs(text)
        + _detect_reflexive(text)
        + _detect_essay_connectives(text)
        + _detect_temporal_fillers(text)
        + _detect_dash_overuse(text)
        + _detect_sentence_uniformity(text)
    )
    penalty = 0.0
    for it in issues:
        sev = it.get("severity")
        penalty += {"major": 1.5, "minor": 0.6}.get(sev, 0.5)
    score = max(0.0, min(10.0, 10.0 - penalty))
    paras = _split_paragraphs(text)
    for it in issues:
        it["paragraph"] = _locate_paragraph(paras, it.get("evidence", ""))
    return {"ai_flavor_score": round(score, 2), "issues": issues}
