#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Export Spring project chapters + outlines into a Node-pipeline-style project dir
so Node/scripts/maintenance/book_reviewer.py can run a whole-book review.

Produces per chapter (zero-padded NNNN):
  chapters/outline/chapter_NNNN.json            <- from novel_outline structured cols
  chapters/outline_review/chapter_NNNN_review.json
  chapters/draft/chapter_NNNN.txt               <- chapter content
  chapters/review/chapter_NNNN_review.json      <- from Spring quality score
  chapters/final/chapter_NNNN.txt               <- chapter content (revised)

Plus config.json (total_chapters, reviewer.min_score, book_reviewer settings).
"""
import sys, json, os, subprocess, urllib.request
from pathlib import Path

PROJECT_ID = sys.argv[1] if len(sys.argv) > 1 else "5"
OUT = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("projects/qimiao-7sec")
TOTAL = int(sys.argv[3]) if len(sys.argv) > 3 else 20

API = "http://localhost:8080/api"


def db_query(sql):
    """Run a SQL query against novel-postgres, return list of dict rows."""
    out = subprocess.run(
        ["docker", "exec", "novel-postgres", "psql", "-U", "novel", "-d", "novel_memory",
         "-t", "-A", "-F", "\t", "-c", sql],
        capture_output=True, text=True, timeout=30
    )
    rows = []
    for line in out.stdout.splitlines():
        if line.strip():
            rows.append(line.split("\t"))
    return rows, out.stderr


def get_outlines():
    sql = ("SELECT chapter_no, title, overall_score, summary, key_events, story_beat, "
           "chapter_goal, foreshadowing_field, power_progression, main_antagonist, emotional_arc "
           "FROM novel_outline WHERE project_id=%s AND status='FINAL' ORDER BY chapter_no;" % PROJECT_ID)
    rows, err = db_query(sql)
    if err and not rows:
        print("DB error:", err[:200]); return {}
    out = {}
    for r in rows:
        if len(r) < 11:
            continue
        ch = int(r[0])
        def parse_json_field(v):
            v = (v or "").strip()
            if not v:
                return []
            try:
                return json.loads(v)
            except Exception:
                return [v]
        out[ch] = {
            "chapter": ch,
            "title": r[1] or f"第{ch}章",
            "overall_score": float(r[2]) if r[2] else None,
            "summary": r[3] or "",
            "key_events": parse_json_field(r[4]),
            "story_beat": r[5] or "",
            "chapter_goal": r[6] or "",
            "foreshadowing": parse_json_field(r[7]),
            "power_progression": r[8] or "",
            "main_antagonist": r[9] or "",
            "emotional_arc": r[10] or "",
        }
    return out


def get_chapters():
    url = f"{API}/projects/{PROJECT_ID}/chapters"
    try:
        return json.loads(urllib.request.urlopen(url, timeout=15).read().decode("utf-8"))
    except Exception as e:
        print("chapters API error:", e); return []


def get_chapter_scores():
    """Scrape quality scores from backend docker logs (one-time)."""
    out = subprocess.run(["docker", "logs", "novel-backend", "--since", "120h"],
                         capture_output=True, text=True, timeout=40)
    scores = {}
    import re
    for line in (out.stdout + out.stderr).splitlines():
        m = re.search(r"reviews done for chapter (\d+), qualityScore=(\d+), deAiScore=(\d+)", line)
        if m:
            ch = int(m.group(1))
            # keep the latest score per chapter
            scores[ch] = {"qualityScore": int(m.group(2)), "deAiScore": int(m.group(3))}
    return scores


def main():
    outlines = get_outlines()
    chapters = {c["chapterNo"]: c for c in get_chapters()}
    scores = get_chapter_scores()
    print(f"outlines for chapters: {sorted(outlines.keys())}")
    print(f"chapters present: {sorted(chapters.keys())}")
    print(f"scores scraped: {sorted(scores.keys())}")

    # build dir structure
    for sub in ("outline", "outline_review", "draft", "review", "final"):
        (OUT / "chapters" / sub).mkdir(parents=True, exist_ok=True)

    exported = 0
    for ch in range(1, TOTAL + 1):
        if ch not in chapters:
            print(f"  ch{ch}: SKIP (no chapter content)")
            continue
        content = chapters[ch].get("content", "") or ""
        ol = outlines.get(ch, {})
        sc = scores.get(ch, {})
        q = sc.get("qualityScore")
        # outline json
        (OUT / "chapters" / "outline" / f"chapter_{ch:04d}.json").write_text(
            json.dumps(ol, ensure_ascii=False), encoding="utf-8")
        # outline review json
        (OUT / "chapters" / "outline_review" / f"chapter_{ch:04d}_review.json").write_text(
            json.dumps({"overall_score": ol.get("overall_score"), "verdict": "通过",
                        "summary": "大纲过审"}, ensure_ascii=False), encoding="utf-8")
        # draft + final text
        (OUT / "chapters" / "draft" / f"chapter_{ch:04d}.txt").write_text(content, encoding="utf-8")
        (OUT / "chapters" / "final" / f"chapter_{ch:04d}.txt").write_text(content, encoding="utf-8")
        # review json (from Spring quality score; convert 0-100 -> 0-10)
        rscore = round(q / 10.0, 1) if q else None
        (OUT / "chapters" / "review" / f"chapter_{ch:04d}_review.json").write_text(
            json.dumps({"overall_score": rscore, "verdict": "通过" if (rscore or 0) >= 7 else "需修改",
                        "summary": f"Spring质量审 qualityScore={q} deAiScore={sc.get('deAiScore')}"},
                       ensure_ascii=False), encoding="utf-8")
        print(f"  ch{ch}: exported {len(content)}字 outlineScore={ol.get('overall_score')} quality={q}")
        exported += 1

    # config.json
    config = {
        "total_chapters": TOTAL,
        "title": "七秒记忆",
        "reviewer": {"min_score": 8.5},
        "book_reviewer": {"workers": 5},
        "mmx_path": "",
    }
    (OUT / "config.json").write_text(json.dumps(config, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\nExported {exported}/{TOTAL} chapters to {OUT}")
    print(f"config.json written (total_chapters={TOTAL}, min_score=8.5)")


if __name__ == "__main__":
    main()
