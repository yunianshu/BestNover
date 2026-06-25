#!/usr/bin/env python3
"""触发项目6的200章纯大纲生成,轮询进度。

用法: python trigger_outline_200.py [chapterCount]
默认 chapterCount=200。输出 jobId,并循环轮询直到完成/失败。
"""
import json
import sys
import time
import urllib.request

BASE = "http://localhost:8080"
PROJECT_ID = 6
COUNT = int(sys.argv[1]) if len(sys.argv) > 1 else 200


def post_json(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data,
                                 headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read().decode("utf-8"))


def get_json(path):
    with urllib.request.urlopen(BASE + path) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    # 尝试创建一个 context pack(若失败则忽略,outlineOnly 模式不依赖它)
    context_pack_id = None
    try:
        cp = post_json(f"/api/projects/{PROJECT_ID}/context-packs",
                       {"chapterNo": 1})
        context_pack_id = cp.get("id")
        print(f"[OK] context pack id={context_pack_id}")
    except Exception as e:
        print(f"[INFO] context pack 创建跳过(outlineOnly 不强依赖): {e}")

    body = {
        "projectId": PROJECT_ID,
        "startChapterNo": 1,
        "chapterCount": COUNT,
        "mode": "draft",
        "outlineOnly": True,
        "skipReviews": True,
        "skipCommit": True,
    }
    if context_pack_id:
        body["contextPackId"] = context_pack_id

    resp = post_json("/api/automation/start", body)
    job_id = resp.get("jobId")
    print(f"[OK] job 已启动 jobId={job_id} (项目{PROJECT_ID}, {COUNT}章纯大纲)")

    # 轮询
    last_chapter = 0
    while True:
        try:
            status = get_json(f"/api/automation/status/{job_id}")
        except Exception as e:
            print(f"[WARN] 轮询失败: {e}")
            time.sleep(15)
            continue

        st = status.get("status")
        cur = status.get("currentChapter")
        total = status.get("totalChapters")
        done = status.get("completedChapters")
        msg = status.get("message", "")
        if cur and cur != last_chapter:
            last_chapter = cur
            print(f"  进度: 第{cur}/{total}章 | {done}章完成 | {msg}")

        if st in ("success", "failed"):
            print(f"\n[DONE] job={job_id} 最终状态={st}")
            print(f"  {msg}")
            if st == "failed":
                print(f"  failedChapter={status.get('failedChapter')}")
            return job_id, st
        time.sleep(20)


if __name__ == "__main__":
    main()
