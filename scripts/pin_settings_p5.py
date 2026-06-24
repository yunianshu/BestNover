#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Pin setting constants into project 5 bible + character to kill drift (finding #11 follow-up).
Mother name/year and protagonist gender/pronoun must be locked explicitly so every chapter
uses the identical setting. Updates existing bible/character rows.
"""
import json, urllib.request, urllib.error

BASE = "http://localhost:8080/api"
PID = 5

def put(path, payload):
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=body,
                                 headers={"Content-Type": "application/json"}, method="PUT")
    try:
        return json.loads(urllib.request.urlopen(req).read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return {"ERR": e.code, "body": e.read().decode("utf-8", "replace")[:300]}


# 1) Add a 'continuity_lock' bible section that pins all the drifting constants.
#    Use the bible POST (new section). Fetch existing to avoid dup.
resp = urllib.request.urlopen(f"{BASE}/projects/{PID}/bible").read().decode("utf-8")
bibles = json.loads(resp)
has_lock = any(b.get("sectionType") == "continuity_lock" for b in bibles)
LOCK_CONTENT = (
    "【全书设定锁定表 —— 每章写作必须严格遵守，禁止任何变更】\n"
    "1. 主角苏砚：男，32岁，澜城市公安局首席法医。全书一律用男性代词「他」（禁止「她」）。\n"
    "2. 母亲姓名：苏黎（全书统一，禁止写成苏蕙兰/苏慧/苏婉清/苏婉等任何其他名字）。\n"
    "3. 母亲死亡时间：十年前（即2016年），苏砚当时22岁。全书统一「十年前」，禁止五年前/十五年前。\n"
    "4. 母亲死因：官方定性「意外」，实则与静默者组织掩盖的记忆技术有关，真相待逐步揭露。\n"
    "5. 母亲遗物：银质胸针，造型为「半开的梅花」（全书统一，禁止栀子花/蝴蝶兰等其他造型）。\n"
    "6. 苏砚能力「七秒」：每日上限3次，过量则头痛/鼻血/短暂失明；只能读「死过」的脑，对活人无效。\n"
    "7. 苏砚幼年失忆：7岁前记忆空白（与母亲死亡无关，是其自身秘密）。\n"
    "8. 故事时间设定：故事发生在2026年的澜城。\n"
    "任何章节若出现与上表矛盾的设定，视为废稿。"
)
if not has_lock:
    body = json.dumps({"sectionType": "continuity_lock", "title": "全书设定锁定表(最高优先级)",
                       "content": LOCK_CONTENT, "priority": 99, "isLocked": True}, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(f"{BASE}/projects/{PID}/bible", data=body,
                                 headers={"Content-Type": "application/json"}, method="POST")
    r = json.loads(urllib.request.urlopen(req).read().decode("utf-8"))
    print("added continuity_lock bible:", r.get("id"))
else:
    print("continuity_lock bible already exists")

# 2) Strengthen protagonist character forbiddenChanges + description to lock gender/pronoun.
resp = urllib.request.urlopen(f"{BASE}/projects/{PID}/characters").read().decode("utf-8")
chars = json.loads(resp)
for c in chars:
    if c["name"] == "苏砚":
        upd = dict(c)
        upd["description"] = ("32岁男性，澜城市公安局首席法医，清瘦、常年黑眼圈、左耳后有烧伤疤。「七秒」能力者。"
                              "【性别男，全书一律用代词「他」，严禁「她」】")
        upd["forbiddenChanges"] = ("【绝对禁止变更】①性别男/代词「他」(禁止「她」) ②母亲姓名苏黎(禁止其他名字) "
                                   "③母亲十年前(2016年)死亡 ④银质胸针为半开梅花造型 ⑤七秒能力每日3次上限、只读死者。"
                                   "违反任何一条视为废稿。")
        r = put(f"/characters/{c['id']}", upd)
        print("updated 苏砚:", "OK" if "id" in r else r)
        break

# 3) Pin mother as an explicit character (so name/year are in the character lock section).
existing_names = {c["name"] for c in chars}
if "苏黎" not in existing_names:
    body = json.dumps({
        "name": "苏黎", "alias": "母亲", "roleType": "supporting",
        "description": "苏砚的母亲，十年前(2016年)因「意外」离世，实与静默者掩盖的记忆技术有关。遗物为银质半开梅花胸针。",
        "personality": "温柔坚韧，生前是某记忆技术研究的早期参与者。",
        "motivation": "(已故)生前保护苏砚、留下胸针作为记忆存储器与线索。",
        "secrets": "曾是SC实验体；胸针内置记忆存储器，存有其临终证据。",
        "speechStyle": "", "dialogueStyle": "", "roleType": "supporting",
        "forbiddenChanges": "【禁止变更】姓名苏黎、十年前(2016)死亡、银质半开梅花胸针。禁止复活或改名。"
    }, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(f"{BASE}/projects/{PID}/characters", data=body,
                                 headers={"Content-Type": "application/json"}, method="POST")
    r = json.loads(urllib.request.urlopen(req).read().decode("utf-8"))
    print("added 苏黎 character:", r.get("id"))
else:
    print("苏黎 character already exists")
print("DONE")
