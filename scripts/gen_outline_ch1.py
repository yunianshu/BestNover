#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Smoke test: generate ONLY chapter 1 outline via browser-driven new flow."""
import sys, json, time
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")

PREMISE = ("第一章：码头浮尸。雨夜，澜城旧码头发现一具男尸。法医苏砚赶赴现场，解剖时下意识握住"
           "母亲遗留的银质胸针。他首次当众展示「七秒」读取能力——触碰死者颅部，读取到死者临终7秒"
           "记忆：一个戴金丝眼镜的男人、一句「封存」、以及闭口人形符号。刑警陆鸢奉命暗中监视苏砚，"
           "二人初次交锋。同时埋下苏砚幼年失忆的暗线。")


def set_input(placeholder, value):
    code = ("(()=>{const el=[...document.querySelectorAll('input')].find(i=>i.placeholder===%r);"
            "if(!el) return 'NOTFOUND';"
            "const s=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
            "s.call(el,%r);el.dispatchEvent(new Event('input',{bubbles:true}));"
            "el.dispatchEvent(new Event('change',{bubbles:true}));return el.value;})()"
            ) % (placeholder, value)
    return wb.evaluate(code)


def set_textarea(value):
    code = ("(()=>{const t=document.querySelector('textarea');if(!t) return 'NOTFOUND';"
            "const s=Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype,'value').set;"
            "s.call(t,%r);t.dispatchEvent(new Event('input',{bubbles:true}));"
            "t.dispatchEvent(new Event('change',{bubbles:true}));return t.value.length;})()"
            ) % (value,)
    return wb.evaluate(code)


def click_gen():
    code = ("(()=>{const b=[...document.querySelectorAll('button')].find(x=>x.textContent.trim()==='生成大纲');"
            "if(!b) return 'NOTFOUND'; b.click(); return 'clicked';})()")
    return wb.evaluate(code)


wb.navigate("http://localhost:3000/outlines")
time.sleep(2)
print("set projectId(5) ->", set_input("2", "5"))
print("set chapterNo(1) ->", set_input("1", "1"))
print("set premise len ->", set_textarea(PREMISE))
print("click generate ->", click_gen())

# poll result card
deadline = time.time() + 360
last = ""
while time.time() < deadline:
    time.sleep(6)
    raw = wb.evaluate("(()=>{const e=document.querySelector('[class*=\"destructive\"]');"
                      "return JSON.stringify({err:e?e.textContent:'',body:document.body.innerText.slice(-1600)})})()")
    try:
        d = json.loads(raw) if isinstance(raw, str) else {}
    except Exception:
        d = {"body": str(raw)}
    body = d.get("body", "")
    if d.get("err") and ("失败" in d["err"] or "error" in d["err"].lower()):
        print("ERROR CARD:", d["err"][:400]); break
    if "评分" in body or "大纲 ID" in body or "赛马生成中" not in body and last != body:
        last = body
    if "评分" in body or "大纲 ID" in body:
        print("RESULT:\n", body[-1200:]); break
    print(".", end="", flush=True)
else:
    print("TIMEOUT. last body tail:", (last or body)[-800:])
