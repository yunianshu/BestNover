#!/usr/bin/env python3
"""2000-章长跑守护(2026-06-26)。两阶段:先 outlineOnly 跑完全部大纲,再 mode=draft 跑正文。

为什么不用 auto_batch.py:它每次重启调 clear_project_data,会清空已生成正文/commit,致命。
本守护不删任何数据,靠"下一个缺失章节"续跑:
- 大纲阶段:首个无 FINAL 大纲的章节 → POST outlineOnly(该章起, batch)。FINAL 存在则 ensureChapterOutlineApproved 自动跳过。
- 正文阶段:首个"有 FINAL 大纲但无 commit"的章节 → POST mode=draft(该章起, batch)。
- 容器重启/MiniMax 抖动后:检测无 running 任务即重新发起,不重做已 commit 章。

用法: python longrun_watchdog.py [--project 8] [--total 2000] [--batch 50] [--poll 60] [--stuck-min 40]
"""
import argparse, json, time, sys, urllib.request, datetime, psycopg2

BASE = "http://localhost:8080"
DB = dict(host="localhost", port=5432, user="novel", password="novel123", dbname="novel_memory")


def now():
    return datetime.datetime.now().strftime("%H:%M:%S")


def http(method, path, body=None, timeout=15):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data,
                                 headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.loads(r.read().decode("utf-8"))


def db_one(q, args=()):
    c = psycopg2.connect(**DB); cur = c.cursor()
    cur.execute(q, args); row = cur.fetchone(); c.close()
    return row


def counts(pid):
    c = psycopg2.connect(**DB); cur = c.cursor()
    cur.execute("select count(*) from novel_outline where project_id=%s and status='FINAL'", (pid,))
    outlines = cur.fetchone()[0]
    cur.execute("select count(distinct chapter_no) from novel_chapter_commit cc join novel_chapter ch on ch.id=cc.chapter_id where ch.project_id=%s", (pid,))
    commits = cur.fetchone()[0]
    c.close()
    return outlines, commits


def first_missing_outline(pid, total):
    # 首个无 FINAL 大纲的章节
    row = db_one("""
        select s.chapter_no from generate_series(1,%s) as s(chapter_no)
        where not exists (select 1 from novel_outline o where o.project_id=%s and o.chapter_no=s.chapter_no and o.status='FINAL')
        order by s.chapter_no limit 1""", (total, pid))
    return row[0] if row else None


def first_missing_commit(pid, total):
    # 首个有 FINAL 大纲但无 commit 的章节
    row = db_one("""
        select s.chapter_no from generate_series(1,%s) as s(chapter_no)
        where exists (select 1 from novel_outline o where o.project_id=%s and o.chapter_no=s.chapter_no and o.status='FINAL')
          and not exists (select 1 from novel_chapter_commit cc join novel_chapter ch on ch.id=cc.chapter_id where ch.project_id=%s and ch.chapter_no=s.chapter_no)
        order by s.chapter_no limit 1""", (total, pid, pid))
    return row[0] if row else None


def my_project_running(pid, stale_min=10):
    """本项目是否有'近期活跃'的 running 任务(按 project 隔离,支持多项目并发)。
    用 novel_pipeline_run 判断;只认 status='RUNNING' 且 updated_at 在 stale_min 分钟内的——
    后端重启会留下 status=RUNNING 但已死的僵尸行,靠时效过滤。
    用 DB 的 now() 算时效(与 updated_at 同时区,避免 host/container 时差)。
    查询失败时保守返回 True(避免重复触发同一项目)。"""
    try:
        c = psycopg2.connect(**DB); cur = c.cursor()
        cur.execute(
            "select count(*) from novel_pipeline_run where project_id=%s and status='RUNNING'"
            " and updated_at > now() - (%s * interval '1 minute')",
            (pid, stale_min))
        n = cur.fetchone()[0]; c.close()
        return n > 0
    except Exception as e:
        print(f"[{now()}] WARN my_project_running 查询失败(保守视为在跑): {e}")
        return True


def start_job(pid, start, count, outline_only):
    body = {"projectId": pid, "startChapterNo": start, "chapterCount": count}
    if outline_only:
        body["outlineOnly"] = True
    else:
        body["mode"] = "draft"
    try:
        r = http("POST", "/api/automation/start", body, timeout=15)
        print(f"[{now()}] START {'outline' if outline_only else 'draft'} ch{start}+{count} -> jobId={r.get('jobId')}")
        return r.get("jobId")
    except Exception as e:
        print(f"[{now()}] WARN start 失败: {e}")
        return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--project", type=int, default=8)
    ap.add_argument("--total", type=int, default=2000)
    ap.add_argument("--batch", type=int, default=50)
    ap.add_argument("--poll", type=int, default=60)
    ap.add_argument("--stale-min", type=int, default=20, help="pipeline_run 超过该分钟未更新视为僵死(默认20,容纳慢章/3轮赛马)")
    args = ap.parse_args()
    pid, total, batch, poll, stale = args.project, args.total, args.batch, args.poll, args.stale_min

    print(f"[{now()}] watchdog 启动: project={pid} total={total} batch={batch} poll={poll}s stale={stale}min (项目隔离,可多开)")
    last_status = None
    while True:
        try:
            outlines, commits = counts(pid)
            running = my_project_running(pid, stale)
            state = f"[p{pid}] outlines={outlines}/{total} commits={commits}/{total} running={'Y' if running else 'N'}"
            if state != last_status:
                print(f"[{now()}] {state}")
                last_status = state

            if outlines >= total and commits >= total:
                print(f"[{now()}] 全部完成! outlines={outlines} commits={commits}")
                break

            if running:
                time.sleep(poll); continue

            # 无 running 任务,决定下一批
            if outlines < total:
                miss = first_missing_outline(pid, total)
                if miss:
                    count = min(batch, total - miss + 1)
                    start_job(pid, miss, count, outline_only=True)
            else:
                miss = first_missing_commit(pid, total)
                if miss:
                    count = min(batch, total - miss + 1)
                    start_job(pid, miss, count, outline_only=False)
        except Exception as e:
            print(f"[{now()}] 守护循环异常(忽略,继续): {e}")
        time.sleep(poll)


if __name__ == "__main__":
    main()
