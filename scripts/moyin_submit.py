#!/usr/bin/env python3
"""把 data/moyin_drafts/chXXX.md 提交进墨印仙途(projectId=8)。

每章做三件事:
1. POST /api/projects/8/chapters   -> 创建 chapter(status=draft)
2. POST /api/chapters/{id}/versions -> 存一份 version(ai_draft, 质量=8)
3. 打印结果

用法:
  python scripts/moyin_submit.py 1
  python scripts/moyin_submit.py 1 2 3   # 批量
  python scripts/moyin_submit.py 1 2 3 --final   # 状态设为 final
"""
import json, re, sys, urllib.request, urllib.error

BASE = "http://localhost:8080"
PROJECT_ID = 8
VERSION_TYPE = "draft"

CN_TITLE_RE = re.compile(r"^#\s*第[一二三四五六七八九十百零\d]+章\s*(.*)$")
CN_NUM = {"一":1,"二":2,"三":3,"四":4,"五":5,"六":6,"七":7,"八":8,"九":9,"十":10,"零":0}


def post(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        BASE + path, data=data,
        headers={"Content-Type": "application/json; charset=utf-8"})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", "replace")
        raise RuntimeError(f"HTTP {e.code} {e.reason} for {path}: {body[:300]}")


def req(path):
    with urllib.request.urlopen(BASE + path, timeout=120) as r:
        return json.loads(r.read().decode("utf-8"))


# 大纲缓存: chapterNo -> outline (startChapterNo 单传会被忽略, 需大 limit 一次拉全)
_OUTLINE_CACHE = None
def outline_for(chapter_no):
    global _OUTLINE_CACHE
    if _OUTLINE_CACHE is None:
        all_o = req(f"/api/projects/{PROJECT_ID}/outlines?startChapterNo=1&limit=10000")
        _OUTLINE_CACHE = {o["chapterNo"]: o for o in all_o}
    return _OUTLINE_CACHE.get(chapter_no)


def put(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        BASE + path, data=data, method="PUT",
        headers={"Content-Type": "application/json; charset=utf-8"})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", "replace")
        raise RuntimeError(f"HTTP {e.code} {e.reason} for {path}: {body[:300]}")


def cn_to_int(s):
    """中文数字 -> int, 支持 十、二十、二十一 等。"""
    if s.isdigit():
        return int(s)
    if s in CN_NUM and s != "十":
        return CN_NUM[s]
    # "十" / "二十" / "二十一" 等
    if s == "十":
        return 10
    if s.startswith("十"):
        return 10 + cn_to_int(s[1:])
    if s.endswith("十"):
        return CN_NUM.get(s[:-1], 1) * 10
    if "十" in s:
        a, b = s.split("十")
        return CN_NUM.get(a, 1) * 10 + (CN_NUM.get(b, 0) if b else 0)
    return None


def parse_draft(path):
    """从 markdown 草稿解析 chapterNo/title/content。"""
    raw = open(path, encoding="utf-8").read()
    lines = raw.splitlines()
    if not lines or not lines[0].startswith("#"):
        raise ValueError(f"{path} 第一行需为 '# 第X章 标题'")
    head = lines[0].lstrip("# ").strip()
    # 第X章 标题
    m = re.match(r"第([一二三四五六七八九十百零\d]+)章\s*(.*)", head)
    if not m:
        raise ValueError(f"{path} 标题格式异常: {head}")
    num_tok, title = m.group(1), m.group(2).strip()
    chapter_no = cn_to_int(num_tok)
    if chapter_no is None:
        raise ValueError(f"{path} 无法解析章号: {num_tok}")
    # 正文 = 去掉标题行后余下
    content = "\n".join(lines[1:]).strip()
    # 只算汉字数(用于打印)
    han = re.findall(r"[\u4e00-\u9fff]", content)
    return chapter_no, title or f"第{chapter_no}章", content, len(han)


def submit(chapter_no, path, status="draft"):
    chapter_no_f, title, content, han = parse_draft(path)
    if chapter_no_f != chapter_no:
        raise ValueError(f"{path} 文件章号 {chapter_no_f} != 传入 {chapter_no}")
    # 从大纲取 summary
    o = outline_for(chapter_no)
    summary = (o.get("summary") if o else "") or ""
    print(f"[ch{chapter_no}] '{title}' 汉字={han} 状态={status} summary={len(summary)}字")

    # 0. 幂等: 查现有 chapters
    existing = req(f"/api/projects/{PROJECT_ID}/chapters")
    prev = next((c for c in existing if c.get("chapterNo") == chapter_no), None)

    if prev:
        cid = prev["id"]
        print(f"   已存在 chapter id={cid} -> PUT 更新")
        ch = put(f"/api/chapters/{cid}", {
            "volumeNo": (chapter_no - 1) // 200 + 1,
            "chapterNo": chapter_no,
            "title": title,
            "content": content,
            "summary": summary,
            "status": status,
        })
    else:
        # 1. 创建 chapter
        ch = post(f"/api/projects/{PROJECT_ID}/chapters", {
            "volumeNo": (chapter_no - 1) // 200 + 1,
            "chapterNo": chapter_no,
            "title": title,
            "content": content,
            "summary": summary,
            "status": status,
        })
        cid = ch["id"]
        print(f"   chapter id={cid}")

    # 2. 存 version(draft)
    ver = post(f"/api/chapters/{cid}/versions", {
        "chapterId": cid,
        "content": content,
        "versionType": VERSION_TYPE,
        "changeSummary": f"GLM-5.2 依据大纲生成 (汉字 {han})",
        "qualityScore": 85,
        "createdBy": "glm-5.2",
    })
    print(f"   version #{ver.get('versionNo')} id={ver.get('id')}")
    return cid


def main():
    args = sys.argv[1:]
    status = "draft"
    if "--final" in args:
        args.remove("--final")
        status = "final_chapter"
    if not args:
        print(__doc__)
        return
    for tok in args:
        n = int(tok)
        path = f"data/moyin_drafts/ch{n:03d}.md"
        try:
            submit(n, path, status)
        except Exception as e:
            print(f"[ch{n}] 失败: {e}")
            raise


if __name__ == "__main__":
    main()
