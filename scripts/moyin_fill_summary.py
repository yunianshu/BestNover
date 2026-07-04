#!/usr/bin/env python3
"""回填墨印仙途(projectId=8) 已入库章节的 summary 字段: 从对应 chapterNo 的大纲取 summary。"""
import json, urllib.request

BASE = "http://localhost:8080"
PROJECT_ID = 8


def get(path):
    with urllib.request.urlopen(BASE + path, timeout=60) as r:
        return json.loads(r.read().decode("utf-8"))


def put(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data, method="PUT",
                                 headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    chapters = get(f"/api/projects/{PROJECT_ID}/chapters")
    if not chapters:
        print("无章节"); return
    nos = sorted(c["chapterNo"] for c in chapters)
    print(f"待回填 {len(nos)} 章: {nos}")
    lo, hi = nos[0], nos[-1]
    # 拉覆盖范围的大纲
    outlines = get(f"/api/projects/{PROJECT_ID}/outlines?startChapterNo={lo}&limit={hi-lo+1}")
    by_no = {o["chapterNo"]: o for o in outlines}

    for c in chapters:
        n = c["chapterNo"]
        o = by_no.get(n)
        if not o:
            print(f"  ch{n}: 未找到大纲, 跳过"); continue
        summary = o.get("summary") or ""
        if (c.get("summary") or "") == summary and summary:
            print(f"  ch{n}: summary 已一致, 跳过"); continue
        put(f"/api/chapters/{c['id']}", {
            "volumeNo": c.get("volumeNo"),
            "chapterNo": n,
            "title": c.get("title"),
            "content": c.get("content"),
            "summary": summary,
            "status": c.get("status"),
        })
        print(f"  ch{n}: summary 已回填 ({len(summary)}字)")


if __name__ == "__main__":
    main()
