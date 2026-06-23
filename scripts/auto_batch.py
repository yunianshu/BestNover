#!/usr/bin/env python3
"""
BestNovel 自动批量生成看护脚本（Self-healing watchdog）。

功能：
1. 启动批量生成并实时监控日志；
2. 检测到任务失败/卡章/异常退出后，自动：
   - 尝试根据已知错误做简单恢复（如仅超时类错误直接重启）；
   - 对需要代码修复的错误，记录后退出，等待人工/agent 介入；
3. 每次重启前自动清空项目已生成数据，避免脏数据；
4. 限制连续重启次数，防止无限循环。

用法：
    python scripts/auto_batch.py --project 2 --context-pack 12 --start 1 --count 1000
"""
import argparse
import datetime
import json
import logging
import os
import re
import subprocess
import sys
import time
import urllib.request

BASE_URL = "http://localhost:8080"
LOG_DIR = "D:/"
MAX_RESTARTS = 3
STUCK_MINUTES = 20

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
    handlers=[logging.StreamHandler(sys.stdout)],
)
logger = logging.getLogger("auto_batch")


def get_latest_log():
    files = sorted(
        [p for p in os.listdir(LOG_DIR) if p.startswith("batch_1000_") and p.endswith(".log")],
        key=lambda p: os.path.getmtime(os.path.join(LOG_DIR, p)),
        reverse=True,
    )
    return os.path.join(LOG_DIR, files[0]) if files else None


def tail_log(path, n=50):
    if not path or not os.path.exists(path):
        return []
    with open(path, "r", encoding="utf-8", errors="ignore") as f:
        return f.readlines()[-n:]


def clear_project_data(project_id):
    try:
        req = urllib.request.Request(
            f"{BASE_URL}/api/projects/{project_id}/clear-generated-data",
            method="POST",
            headers={},
        )
        resp = urllib.request.urlopen(req, timeout=60)
        data = json.loads(resp.read().decode("utf-8"))
        logger.info("已清空项目 %s 数据: %s", project_id, data)
        return True
    except Exception as e:
        logger.error("清空项目数据失败: %s", e)
        return False


def restart_backend_and_worker():
    """重启 backend 与 ai-worker 容器，确保无遗留自动化任务线程。"""
    try:
        logger.info("正在重启 backend 与 ai-worker 容器...")
        subprocess.run(["docker", "restart", "novel-backend", "novel-ai-worker"], check=True, timeout=120)
        logger.info("容器重启完成，等待服务就绪...")
        time.sleep(15)
        # 等待 backend 健康
        for _ in range(30):
            try:
                urllib.request.urlopen(f"{BASE_URL}/api/projects", timeout=5)
                break
            except Exception:
                time.sleep(2)
        logger.info("backend 已就绪")
    except Exception as e:
        logger.error("重启容器失败: %s", e)


def run_batch(project_id, context_pack_id, start, count, log_path):
    cmd = [
        sys.executable,
        "scripts/batch_generate.py",
        "--project", str(project_id),
        "--context-pack", str(context_pack_id),
        "--start", str(start),
        "--count", str(count),
        "--log", log_path,
    ]
    logger.info("启动批量生成: %s", " ".join(cmd))
    env = os.environ.copy()
    env["PYTHONIOENCODING"] = "utf-8"
    return subprocess.Popen(
        cmd,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        encoding="utf-8",
        errors="replace",
        env=env,
    )


def classify_error(log_lines):
    text = "".join(log_lines)

    if "修订后字数不足" in text:
        return "revise_too_short", "改写后端点返回字数不足（<3000），需要优化改写 prompt/后端重试逻辑"

    if "Read timed out" in text or "LLM 请求超时" in text or "Unexpected end of file" in text:
        return "timeout", "LLM 调用超时或连接中断"

    if "无法解析 JSON" in text or "JSON" in text:
        return "json_parse", "Worker 返回 JSON 解析失败"

    if "卡章检测" in text:
        return "stuck", f"{STUCK_MINUTES} 分钟无进展，疑似卡章"

    if "任务结束: failed" in text or "失败" in text:
        return "unknown_failure", "任务失败（未识别具体原因）"

    return None, None


def is_transient_error(error_type):
    return error_type in ("timeout",)


def find_running_batch():
    """查询后端是否有运行中的自动化批量任务。"""
    try:
        req = urllib.request.Request(f"{BASE_URL}/api/automation/active", method="GET")
        resp = urllib.request.urlopen(req, timeout=10)
        data = json.loads(resp.read().decode("utf-8"))
        for job in data:
            if job.get("status") == "running":
                return job
    except Exception as e:
        logger.warning("查询活跃任务失败: %s", e)
    return None


def monitor_existing_batch(job, log_path):
    """附加到已存在的运行中任务，轮询状态并实时输出日志。"""
    job_id = job.get("jobId")
    logger.info("发现已有运行中批量任务 %s，直接附加监控", job_id)
    logger.info("当前进度: 第 %s/%s 章，已完成 %s 章", job.get("currentChapter"), job.get("totalChapters"), job.get("completedChapters"))

    last_lines = []
    last_log_size = 0

    while True:
        # 轮询状态
        try:
            req = urllib.request.Request(f"{BASE_URL}/api/automation/status/{job_id}", method="GET")
            resp = urllib.request.urlopen(req, timeout=10)
            status = json.loads(resp.read().decode("utf-8"))
            current_status = status.get("status")
            if current_status != "running":
                logger.info("任务 %s 已结束: %s | %s", job_id, current_status, status.get("message"))
                break
        except Exception as e:
            logger.warning("查询任务状态失败: %s", e)

        # 输出新增日志
        try:
            if os.path.exists(log_path):
                current_size = os.path.getsize(log_path)
                if current_size != last_log_size:
                    with open(log_path, "r", encoding="utf-8", errors="ignore") as f:
                        f.seek(last_log_size)
                        new_lines = f.readlines()
                    for line in new_lines:
                        print(line, end="")
                        last_lines.append(line)
                        if len(last_lines) > 200:
                            last_lines.pop(0)
                    last_log_size = current_size
        except Exception as e:
            logger.warning("读取日志失败: %s", e)

        time.sleep(5)

    # 再读取一次剩余日志
    try:
        if os.path.exists(log_path):
            with open(log_path, "r", encoding="utf-8", errors="ignore") as f:
                f.seek(last_log_size)
                for line in f:
                    print(line, end="")
                    last_lines.append(line)
                    if len(last_lines) > 200:
                        last_lines.pop(0)
    except Exception:
        pass

    error_type, error_msg = classify_error(last_lines)
    return error_type, error_msg


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--project", type=int, required=True)
    parser.add_argument("--context-pack", type=int, required=True)
    parser.add_argument("--start", type=int, default=1)
    parser.add_argument("--count", type=int, default=1000)
    parser.add_argument("--max-restarts", type=int, default=MAX_RESTARTS)
    args = parser.parse_args()

    restart_count = 0
    version = 1
    start_timestamp = datetime.datetime.now().strftime("%Y%m%d_%H%M%S")

    while restart_count <= args.max_restarts:
        log_path = f"{LOG_DIR}batch_1000_auto_{start_timestamp}_v{version}.log"

        # 首次启动时，如果后端已有运行中任务，直接附加监控，避免重复启动
        if restart_count == 0:
            running = find_running_batch()
            if running:
                error_type, error_msg = monitor_existing_batch(running, log_path)
                if error_type is None:
                    logger.info("已有批量任务正常结束")
                    sys.exit(0)
                logger.error("已有批量任务异常退出，error_type=%s, message=%s", error_type, error_msg)
                if error_type == "revise_too_short":
                    logger.error("检测到改写后字数不足，需要代码/prompt 修复。请检查并优化 DEAI_REVISION_PROMPT 或 revise-chapter 重试逻辑。")
                    sys.exit(2)
                restart_count += 1
                version += 1
                logger.info("准备第 %d 次自动恢复重启...", restart_count)
                time.sleep(10)
                continue
            # 首次启动且无运行中任务，清空旧数据，避免脏上下文
            logger.info("首次启动，清空项目 %s 历史生成数据...", args.project)
            clear_project_data(args.project)
            time.sleep(2)

        if restart_count > 0:
            logger.info("第 %d 次重启，先重启容器并清空项目数据...", restart_count)
            restart_backend_and_worker()
            clear_project_data(args.project)
            time.sleep(3)

        proc = run_batch(args.project, args.context_pack, args.start, args.count, log_path)
        last_lines = []

        while proc.poll() is None:
            line = proc.stdout.readline()
            if line:
                print(line, end="")
                last_lines.append(line)
                if len(last_lines) > 200:
                    last_lines.pop(0)
            else:
                time.sleep(1)

        # 读取剩余输出
        for line in proc.stdout:
            print(line, end="")
            last_lines.append(line)
            if len(last_lines) > 200:
                last_lines.pop(0)

        returncode = proc.returncode
        error_type, error_msg = classify_error(last_lines)

        if returncode == 0 and error_type is None:
            logger.info("批量任务正常结束")
            sys.exit(0)

        logger.error("批量任务异常退出，returncode=%s, error_type=%s, message=%s", returncode, error_type, error_msg)

        if error_type == "revise_too_short":
            logger.error("检测到改写后字数不足，需要代码/prompt 修复。请检查并优化 DEAI_REVISION_PROMPT 或 revise-chapter 重试逻辑。")
            sys.exit(2)

        restart_count += 1
        version += 1
        logger.info("准备第 %d 次自动恢复重启...", restart_count)
        time.sleep(10)

    logger.error("超过最大重启次数 %d，停止自动恢复", args.max_restarts)
    sys.exit(6)


if __name__ == "__main__":
    main()
