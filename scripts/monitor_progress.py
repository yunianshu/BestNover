#!/usr/bin/env python3
"""2000-章生成进度监控(2026-06-26)。无引号转义问题,直接 python scripts/monitor_progress.py 即可。
随时跑、跑多少次都行,只读不写。可加 --project 改项目(默认8),--watch 每60秒刷新。
"""
import argparse, psycopg2, sys, io, time, datetime

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8")
DB = dict(host="localhost", port=5432, user="novel", password="novel123", dbname="novel_memory")

BEAT_LABELS = {
    "catalyst": "开端", "rising_action": "上升推进", "midpoint": "中点转折",
    "all_is_lost": "至暗时刻", "dark_night": "低谷反弹", "finale": "终局",
    "fun_and_games": "换节奏", "bad_guys_close_in": "反派逼近",
}


def snapshot(pid, total):
    c = psycopg2.connect(**DB); cur = c.cursor()
    cur.execute("select count(*), coalesce(max(chapter_no),0) from novel_outline where project_id=%s and status='FINAL'", (pid,))
    outl_n, outl_max = cur.fetchone()
    cur.execute("""select count(distinct ch.chapter_no) from novel_chapter_commit cc
                   join novel_chapter ch on ch.id=cc.chapter_id where ch.project_id=%s""", (pid,))
    commit_n = cur.fetchone()[0]
    cur.execute("select story_beat, count(*) from novel_outline where project_id=%s and status='FINAL' group by story_beat order by count(*) desc", (pid,))
    beats = dict(cur.fetchall())
    cur.execute("select round(avg(overall_score)::numeric,2), min(overall_score), max(overall_score) from novel_outline where project_id=%s and status='FINAL'", (pid,))
    avg, mn, mx = cur.fetchone()
    cur.execute("select chapter_no,title from novel_outline where project_id=%s and status='FINAL' order by chapter_no desc limit 1", (pid,))
    latest = cur.fetchone()
    cur.execute("select name, current_realm from novel_character_state cs join novel_character c on c.id=cs.character_id "
                "where cs.project_id=%s and cs.current_realm is not null order by cs.id desc limit 5", (pid,))
    realms = cur.fetchall()
    # 未回收伏笔数(超期 dangling)
    cur.execute("select count(*) from novel_foreshadowing where project_id=%s and current_status<>'已回收'", (pid,))
    open_fs = cur.fetchone()[0]
    c.close()
    pct_o = round(100*outl_n/total, 1)
    pct_c = round(100*commit_n/total, 1)
    print(f"\n==== {datetime.datetime.now().strftime('%Y-%m-%d %H:%M:%S')} 项目{pid} ====")
    print(f"大纲: {outl_n}/{total} ({pct_o}%)  最新 ch{outl_max}  | 正文: {commit_n}/{total} ({pct_c}%)")
    if avg: print(f"大纲分数: 均{avg} / 最低{round(float(mn),2)} / 最高{round(float(mx),2)}")
    if beats: print("节拍分布:", {BEAT_LABELS.get(k, k): v for k, v in beats.items()})
    if latest: print(f"最新大纲: ch{latest[0]} {latest[1]}")
    if realms: print(f"境界跟踪(近5): {[(r[0],r[1]) for r in realms]}")
    else: print("境界跟踪: (正文阶段才会出现)")
    print(f"未回收伏笔: {open_fs} 条")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--project", type=int, default=8)
    ap.add_argument("--total", type=int, default=2000)
    ap.add_argument("--watch", type=int, default=0, help="循环刷新间隔秒数(0=只跑一次)")
    args = ap.parse_args()
    while True:
        try:
            snapshot(args.project, args.total)
        except Exception as e:
            print(f"[出错] {e}")
        if args.watch <= 0:
            break
        time.sleep(args.watch)


if __name__ == "__main__":
    main()
