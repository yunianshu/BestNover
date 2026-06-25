#!/usr/bin/env python3
"""大纲审查报告生成器:从DB读取项目的大纲,输出质量审查报告。

用法: python outline_audit_report.py [projectId] [chapterFrom] [chapterTo]
默认 projectId=6, 全部章节。

报告维度:
1. 覆盖率与失败率(FINAL/非FINAL/缺失)
2. beat 节拍分布(检测注水腰/缺失关键节拍)
3. 关键节拍位置校验(catalyst/midpoint/all_is_lost/finale 是否落在正确章)
4. 伏笔台账(dangling/回收率)
5. 跨章连贯(标题/目标重复检测、key_events 雷同)
6. 评分分布
"""
import json
import re
import sys
import subprocess
from collections import Counter

PID = int(sys.argv[1]) if len(sys.argv) > 1 else 6
CFROM = int(sys.argv[2]) if len(sys.argv) > 2 else 0
CTO = int(sys.argv[3]) if len(sys.argv) > 3 else 9999
# 全书规划总章数(从bible总纲文本抠,如"全书200章"),用于beat位置校验的期望值
TOTAL_CHAPTERS = int(sys.argv[4]) if len(sys.argv) > 4 else 200


def db_query(sql):
    r = subprocess.run(
        ["docker", "exec", "novel-postgres", "psql", "-U", "novel", "-d", "novel_memory",
         "-t", "-A", "-F", "|||", "-c", sql],
        capture_output=True, text=True, encoding="utf-8")
    return [ln.split("|||") for ln in r.stdout.strip().split("\n") if ln]


def expected_beat(ch, total):
    n, tot = ch, total or 20
    if n <= 2: return "catalyst"
    if n >= tot: return "finale"
    if n >= tot - 2: return "all_is_lost"
    if n == max(3, tot // 2): return "midpoint"
    return None


BEAT_GROUPS = {
    "catalyst": "开端催化", "setup": "开端铺垫", "opening_image": "开端", "theme_stated": "开端",
    "rising_action": "上升", "fun_and_games": "上升", "b_story": "上升", "debate": "上升",
    "break_into_two": "上升", "bad_guys_close_in": "上升",
    "midpoint": "中点转折", "all_is_lost": "至暗时刻", "dark_night": "低谷反弹",
    "dark_moment": "低谷", "break_into_three": "终局启动",
    "finale": "终局高潮", "final_image": "终局", "transition": "过渡", "normal": "日常",
}

# DB 里 LLM 可能存了简写,报告里归一化为规范值(与 OutlineStructureValidator 别名一致)
BEAT_ALIASES = {
    "rising": "rising_action", "rise": "rising_action", "dark": "dark_night",
    "climax": "finale", "resolution": "final_image", "opening": "opening_image",
    "inciting": "catalyst", "inciting_incident": "catalyst",
}


def norm_beat(b):
    b = (b or "").strip().lower().replace("-", "_").replace(" ", "_")
    return BEAT_ALIASES.get(b, b)

# 读取大纲
rows = db_query(
    f"SELECT chapter_no,status,story_beat,overall_score,chapter_goal,key_events,foreshadowing_field "
    f"FROM novel_outline WHERE project_id={PID} ORDER BY chapter_no;")
outlines = []
for ln in rows:
    if len(ln) < 7:
        continue
    ch = int(ln[0]) if ln[0].isdigit() else 0
    if not (CFROM <= ch <= CTO):
        continue
    outlines.append({
        "ch": ch, "status": ln[1], "beat": ln[2] or "",
        "score": float(ln[3]) if ln[3] not in ("", None) else None,
        "goal": ln[4] or "", "events": ln[5] or "", "foreshadow": ln[6] or "",
    })

total_target = db_query(f"SELECT COUNT(*) FROM novel_outline WHERE project_id={PID}")[0][0]
finals = [o for o in outlines if o["status"] == "FINAL"]
non_finals = [o for o in outlines if o["status"] != "FINAL"]

print("=" * 70)
print(f"  大纲审查报告 — 项目 {PID} (范围 {CFROM}-{CTO})")
print("=" * 70)

# ── 1. 覆盖率 ──
print("\n## 1. 覆盖率与失败率")
print(f"  生成范围: 第 {CFROM}-{CTO} 章")
max_ch = max((o["ch"] for o in outlines), default=0)
expected_set = set(range(CFROM or 1, (CTO if CTO < 9999 else max_ch) + 1)) if outlines else set()
actual_set = set(o["ch"] for o in outlines)
missing = sorted(expected_set - actual_set)
print(f"  FINAL: {len(finals)} 章 | 非FINAL: {len(non_finals)} 章 | 缺失章: {len(missing)} 章")
if missing:
    print(f"  缺失章号: {missing[:30]}{'...' if len(missing)>30 else ''}")
if outlines:
    success_rate = len(finals) / len(outlines) * 100
    print(f"  成功率: {success_rate:.1f}% (FINAL/已尝试)")
    if non_finals:
        nf_chs = [o["ch"] for o in non_finals]
        print(f"  失败章(非FINAL): {nf_chs[:30]}{'...' if len(nf_chs)>30 else ''}")

# ── 2. beat 分布 ──
print("\n## 2. story_beat 节拍分布")
beats = Counter(norm_beat(o["beat"]) for o in finals if o["beat"])
print(f"  (基于 {len(finals)} 章 FINAL)")
for beat, cnt in beats.most_common():
    grp = BEAT_GROUPS.get(beat, "?")
    bar = "█" * cnt
    print(f"    {beat:20s} [{grp}] {cnt:2d} {bar}")

# 连续同 beat 检测(注水腰)
print("\n  连续同节拍段(注水腰风险,>=3连):")
seqs = []
cur_beat, cur_start, cur_cnt = None, 0, 0
for o in sorted(finals, key=lambda x: x["ch"]):
    b = norm_beat(o["beat"])
    if b == cur_beat:
        cur_cnt += 1
    else:
        if cur_cnt >= 3 and cur_beat:
            seqs.append((cur_beat, cur_start, cur_start + cur_cnt - 1, cur_cnt))
        cur_beat, cur_start, cur_cnt = b, o["ch"], 1
if cur_cnt >= 3 and cur_beat:
    seqs.append((cur_beat, cur_start, cur_start + cur_cnt - 1, cur_cnt))
if seqs:
    for b, s, e, c in seqs:
        print(f"    ⚠ {b} 连续 {c} 章 (第{s}-{e}章)")
else:
    print("    ✓ 无 >=3 章连续同节拍")

# ── 3. 关键节拍位置校验 ──
print("\n## 3. 关键节拍位置校验 (本批阶段4修复)")
if finals:
    total = TOTAL_CHAPTERS
    checks = []
    for o in finals:
        exp = expected_beat(o["ch"], total)
        if exp:
            checks.append((o["ch"], exp, norm_beat(o["beat"])))
    if checks:
        mism = [(c, e, a) for c, e, a in checks if a != e]
        print(f"  关键节拍点 {len(checks)} 个, 位置匹配 {len(checks)-len(mism)}/{len(checks)}")
        if mism:
            print(f"  位置不匹配:")
            for c, e, a in mism[:15]:
                print(f"    第{c}章: 期望 {e}, 实际 {a}")
    else:
        print("  本范围无关键节拍点(catalyst/midpoint/all_is_lost/finale)")

# ── 4. 跨章重复检测 ──
print("\n## 4. 跨章重复检测 (标题/目标/key_events 雷同)")
goals = [o["goal"][:30] for o in finals if o["goal"]]
goal_dupes = {g: cnt for g, cnt in Counter(goals).items() if cnt > 1}
if goal_dupes:
    print(f"  ⚠ 章节目标雷同 (前30字):")
    for g, c in goal_dupes.items():
        print(f"    {c}次: {g}")
else:
    print("  ✓ 无完全雷同的章节目标(前30字)")

# key_events 动词模式粗略去重
print("\n  key_events 高频词(出现>=3次的短词,提示事件模式重复):")
all_words = []
for o in finals:
    for ev in re.findall(r'[\u4e00-\u9fa5]{2,6}', o["events"]):
        all_words.append(ev)
word_cnt = Counter(all_words)
hot = [(w, c) for w, c in word_cnt.most_common(15) if c >= 3]
if hot:
    for w, c in hot:
        print(f"    {w}: {c}次")
else:
    print("  ✓ 无明显高频事件词")

# ── 5. 评分 ──
print("\n## 5. 评分分布")
scores = [o["score"] for o in finals if o["score"] is not None]
if scores:
    scores_sorted = sorted(scores)
    n = len(scores_sorted)
    avg = sum(scores) / n
    median = scores_sorted[n // 2]
    low = [o for o in finals if o["score"] is not None and o["score"] < 7.0]
    print(f"  样本 {n} 章 | 均分 {avg:.2f} | 中位 {median:.1f} | 最低 {min(scores):.1f} | 最高 {max(scores):.1f}")
    if low:
        print(f"  低分章(<7.0): {len(low)} 章 — {[(o['ch'],o['score']) for o in low][:15]}")
else:
    print("  无评分数据")

# ── 6. 伏笔 ──
print("\n## 6. 伏笔台账 (本批阶段1-3修复)")
planted = sum(1 for o in finals if "[埋]" in o["foreshadow"] or "埋" in o["foreshadow"])
resolved = sum(1 for o in finals if "[收]" in o["foreshadow"] or "回收" in o["foreshadow"] or "收" in o["foreshadow"])
print(f"  埋设标记: {planted} 章含 | 回收标记: {resolved} 章含")
fids = set()
for o in finals:
    for m in re.findall(r'F0\d+', o["foreshadow"]):
        fids.add(m)
print(f"  涉及伏笔编号: {sorted(fids) if fids else '无明确编号'}")

print("\n" + "=" * 70)
print("  报告结束")
print("=" * 70)
