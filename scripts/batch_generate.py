#!/usr/bin/env python3
"""
BestNovel 批量小说生成脚本。
调用后端 /api/automation/start 接口，轮询进度，记录日志，卡章自动停止。
用法：
    python scripts/batch_generate.py --project 2 --context-pack 12 --start 1 --count 1000 --skip-reviews --skip-commit
"""
import argparse
import json
import logging
import sys
import time
import urllib.request

BASE_URL = "http://localhost:8080"


def post(path, body):
    data = json.dumps(body).encode("utf-8")
    req = urllib.request.Request(
        f"{BASE_URL}{path}",
        data=data,
        headers={"Content-Type": "application/json; charset=utf-8"},
    )
    resp = urllib.request.urlopen(req, timeout=60)
    return json.loads(resp.read().decode("utf-8"))


def get(path):
    req = urllib.request.Request(f"{BASE_URL}{path}")
    resp = urllib.request.urlopen(req, timeout=60)
    return json.loads(resp.read().decode("utf-8"))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=int, default=None)
    parser.add_argument("--context-pack", type=int, default=None)
    parser.add_argument("--start", type=int, default=1)
    parser.add_argument("--count", type=int, default=1000)
    parser.add_argument("--mode", default="draft")
    parser.add_argument("--skip-reviews", action="store_true")
    parser.add_argument("--skip-commit", action="store_true")
    parser.add_argument("--log", default="batch_generate.log")
    parser.add_argument("--job-id", type=str, default=None, help="仅监控已有任务，不创建新任务")
    args = parser.parse_args()

    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s [%(levelname)s] %(message)s",
        handlers=[logging.FileHandler(args.log, encoding="utf-8"), logging.StreamHandler(sys.stdout)],
    )
    logger = logging.getLogger("batch_generate")

    job_id = args.job_id
    if job_id:
        logger.info("恢复监控任务: %s", job_id)
    else:
        if args.project is None or args.context_pack is None:
            logger.error("启动新任务时需要同时提供 --project 和 --context-pack")
            sys.exit(1)
        logger.info(
            "启动批量生成: project=%s context_pack=%s start=%s count=%s skip_reviews=%s skip_commit=%s",
            args.project, args.context_pack, args.start, args.count, args.skip_reviews, args.skip_commit,
        )

        body = {
            "projectId": args.project,
            "contextPackId": args.context_pack,
            "startChapterNo": args.start,
            "chapterCount": args.count,
            "mode": args.mode,
            "skipReviews": args.skip_reviews,
            "skipCommit": args.skip_commit,
        }
        try:
            resp = post("/api/automation/start", body)
        except Exception as e:
            logger.error("启动任务失败: %s", e)
            sys.exit(1)

        job_id = resp.get("jobId")
        logger.info("任务已创建: %s", job_id)

    last_status = None
    stuck_counter = 0
    last_chapter = None
    while True:
        time.sleep(5)
        try:
            status = get(f"/api/automation/status/{job_id}")
        except Exception as e:
            logger.warning("轮询状态失败: %s", e)
            continue

        current = status.get("currentChapter")
        state = status.get("status")
        msg = status.get("message", "")
        completed = status.get("completedChapters", 0)
        total = status.get("totalChapters", args.count)

        if state != last_status or current != last_chapter:
            logger.info("状态: %s | 第 %s 章 | 完成 %s/%s | %s", state, current, completed, total, msg)
            last_status = state
            last_chapter = current
            stuck_counter = 0
        else:
            stuck_counter += 1
            if stuck_counter >= 180:  # 15 分钟无变化视为卡章
                logger.error("卡章检测: 第 %s 章超过 15 分钟无进展，停止任务", current)
                try:
                    post(f"/api/automation/{job_id}/stop", {})
                except Exception as e:
                    logger.warning("调用停止接口失败: %s", e)
                sys.exit(2)

        if state in ("success", "failed", "stopped"):
            logger.info("任务结束: %s | %s", state, msg)
            sys.exit(0 if state == "success" else 1)


if __name__ == "__main__":
    main()
