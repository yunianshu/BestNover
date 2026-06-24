#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Chapter post-generation normalizer (fixes finding #12: setting/pronoun drift).

Applies deterministic regex replacements to normalize the LLM-induced drift across
chapters so the whole book uses one consistent setting. Operates on the exported
Node-project chapter files (projects/qimiao-7sec/chapters/final/*.txt).

Normalizations:
1. Mother name: 苏蕙兰/苏慧/苏婉清/苏婉 → 苏黎
2. Mother death year: 十五年前/1993/2003/2005 → 十年前/2016
3. Protagonist pronoun: in chapters where 苏砚 was written as female (她 dominant
   referring to him), swap standalone 她→他 while preserving 她 adjacent to known
   female names (陆鸢/苏黎/母亲/妈妈/沈渊(if female)).
4. Title: normalize chapter heading to 「第N章」 per chapter number (parsed from filename).

Idempotent: re-running yields the same result. Writes a report of changes made.
"""
import re, glob, json, sys
from pathlib import Path

SRC = Path("projects/qimiao-7sec/chapters/final")
DRAFT = Path("projects/qimiao-7sec/chapters/draft")
REPORT = []

# Known female names whose adjacent 她 must be preserved
FEMALE_NAMES = ["陆鸢", "苏黎", "母亲", "妈妈", "苏蕙兰", "苏慧", "苏婉清", "苏婉", "林姐", "刘姐"]

# Mother name aliases -> canonical
NAME_MAP = {
    "苏蕙兰": "苏黎", "苏慧": "苏黎", "苏婉清": "苏黎", "苏婉": "苏黎",
}
# Year aliases -> canonical (十年前 = 2016)
YEAR_MAP = {
    "十五年前": "十年前",
    "1993": "2016", "2003": "2016", "2005": "2016",
}


def normalize_name(text):
    changes = 0
    for alias, canon in NAME_MAP.items():
        # avoid double-replacing: only replace alias, not the canon
        n = text.count(alias)
        if n:
            text = text.replace(alias, canon)
            changes += n
    return text, changes


def normalize_year(text):
    changes = 0
    for alias, canon in YEAR_MAP.items():
        n = text.count(alias)
        if n:
            text = text.replace(alias, canon)
            changes += n
    return text, changes


def normalize_pronoun(text, chapter_no):
    """For chapters where protagonist was written female (她 dominant), convert
    standalone 她→他. Preserve 她 near female names (within 6 chars)."""
    he = text.count("他")
    she = text.count("她")
    # Only normalize if 她 heavily dominates (protagonist-as-female signature)
    if she <= he or she < 20:
        return text, 0
    out = []
    i = 0
    changed = 0
    while i < len(text):
        ch = text[i]
        if ch == "她":
            # look at a window around this 她 for a female name
            window = text[max(0, i - 6):i + 7]
            near_female = any(fn in window for fn in FEMALE_NAMES)
            if near_female:
                out.append("她")  # legitimate female referent
            else:
                out.append("他")  # protagonist mis-gendered
                changed += 1
        else:
            out.append(ch)
        i += 1
    return "".join(out), changed


def normalize_title(text, chapter_no):
    """Ensure first non-empty line is a proper 第N章 heading."""
    lines = text.split("\n")
    # find first non-empty line
    idx = next((k for k, l in enumerate(lines) if l.strip()), 0)
    first = lines[idx].strip()
    # strip leading markdown hashes
    title_body = re.sub(r"^#+\s*", "", first)
    # if it already starts with 第N章 keep; else prepend canonical
    canonical = f"第{chapter_no}章"
    if not title_body.startswith(canonical):
        # replace the whole first line with canonical + original title if it had a subtitle
        subtitle = title_body.replace(canonical, "").strip("：:· -—")
        new_title = canonical + (f" {subtitle}" if subtitle else "")
        lines[idx] = new_title
        return "\n".join(lines), (first != lines[idx])
    return text, False


def main():
    total_name = total_year = total_pron = total_title = 0
    for f in sorted(SRC.glob("chapter_*.txt")):
        ch = int(f.stem.split("_")[1])
        text = f.read_text(encoding="utf-8")
        orig_len = len(text)
        text, nc = normalize_name(text)
        text, yc = normalize_year(text)
        text, pc = normalize_pronoun(text, ch)
        text, tc = normalize_title(text, ch)
        f.write_text(text, encoding="utf-8")
        # also update draft copy
        d = DRAFT / f.name
        if d.exists():
            d.write_text(text, encoding="utf-8")
        total_name += nc; total_year += yc; total_pron += pc; total_title += tc
        REPORT.append({"chapter": ch, "name_fixes": nc, "year_fixes": yc,
                       "pronoun_fixes": pc, "title_fixed": tc})
    print(f"Normalized {len(REPORT)} chapters:")
    print(f"  name fixes: {total_name}  (→苏黎)")
    print(f"  year fixes: {total_year}  (→十年前/2016)")
    print(f"  pronoun fixes: {total_pron}  (她→他 for protagonist)")
    print(f"  title fixes: {total_title}")
    Path("projects/qimiao-7sec/reports/normalization_report.json").write_text(
        json.dumps(REPORT, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
