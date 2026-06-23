#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate chapter outline(s) via the browser-driven outlines page (new flow).

Drives the real localhost:3000/outlines page through kimi-webbridge (UTF-8 safe),
so we genuinely exercise the web flow + Spring OutlinerService race (2 candidates x 2 rounds).
"""
import sys, json, time
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")

CHAPTERS = [
    (1, "第一章：码头浮尸。雨夜，澜城旧码头发现一具男尸。法医苏砚赶赴现场，解剖时下意识握住母亲遗留的银质胸针。他首次当众展示「七秒」读取能力——触碰死者颅部，读取到死者临终7秒记忆：一个戴金丝眼镜的男人、一句「封存」、以及闭口人形符号。刑警陆鸢奉命暗中监视苏砚，二人初次交锋。同时埋下苏砚幼年失忆的暗线。"),
    (2, "第二章：七秒的代价。苏砚因连续读取付出代价：剧烈头痛、鼻血、短暂失明。陆鸢调取苏砚档案，发现他7岁前记忆完全空白、母亲十年前离奇死亡被列为意外。苏砚独自回忆母亲，胸针在掌心微微发烫。案件推进：死者身份确认是某生物实验室研究员。"),
    (3, "第三章：失忆的童年。通过死者记忆碎片，苏砚追查到一个被废弃的诊所。他在此遭遇静默者的第一次警告——匿名恐吓与监控。陆鸢以「保护」之名介入，两人被迫短暂合作。本章强化苏砚失忆之谜与能力的危险边界，为后续失控埋伏笔。"),
]


def set_input_by_placeholder(placeholder, value):
    # find input whose placeholder matches, set via React-compatible native setter
    code = (
        "(()=>{const el=[...document.querySelectorAll('input')].find(i=>i.placeholder===%r);"
        "if(!el) return 'NOTFOUND';"
        "const setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
        "setter.call(el,%r);"
        "el.dispatchEvent(new Event('input',{bubbles:true}));"
        "el.dispatchEvent(new Event('change',{bubbles:true}));"
        "return el.value;})()"
    ) % (placeholder, value)
    return wb.evaluate(code)


def set_textarea(value):
    code = (
        "(()=>{const t=document.querySelector('textarea');if(!t) return 'NOTFOUND';"
        "const setter=Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype,'value').set;"
        "setter.call(t,%r);"
        "t.dispatchEvent(new Event('input',{bubbles:true}));"
        "t.dispatchEvent(new Event('change',{bubbles:true}));"
        "return t.value.length;})()"
    ) % (value)
    return wb.evaluate(code)


def click_submit():
    # the submit button is the one with text '生成大纲'
    code = (
        "(()=>{const b=[...document.querySelectorAll('button')].find(x=>x.textContent.trim()==='生成大纲');"
        "if(!b) return 'NOTFOUND'; b.click(); return 'clicked';})()"
    )
    return wb.evaluate(code)


def read_result(timeout=360):
    """Poll the result card for the generated outline summary + score."""
    deadline = time.time() + timeout
    while time.time() < deadline:
        txt = wb.evaluate("(()=>{const c=document.querySelector('[class*=\"destructive\"]');"
                          "const err=c?c.textContent:'';const cards=[...document.querySelectorAll('h3,div')];"
                          "const body=document.body.innerText;return JSON.stringify({err,body:body.slice(-1500)})})()")
        try:
            d = json.loads(txt) if isinstance(txt, str) else {"body": str(txt)}
        except Exception:
            d = {"body": str(txt)}
        body = d.get("body", "")
        if "评分" in body or "score" in body.lower() or "生成失败" in body or "error" in body.lower()[:200]:
            return d
        time.sleep(5)
    return {"body": "TIMEOUT", "tail": txt}


def main():
    wb.navigate("http://localhost:3000/outlines")
    time.sleep(2)
    # set projectId input (placeholder '2') to 5
    print("set projectId ->", set_input_by_placeholder("2", "5"))
    results = []
    for ch, premise in CHAPTERS:
        print(f"\n=== Chapter {ch} outline race ===")
        # reset chapterNo input (placeholder '1')
        print("set chapterNo ->", set_input_by_placeholder("1", str(ch)))
        print("set premise len ->", set_textarea(premise))
        print("submit ->", click_submit())
        res = read_result()
        tail = res.get("body", "")
        print("RESULT tail:", tail[-900:])
        results.append({"chapter": ch, "tail": tail[-1500:]})
    print("\n=== ALL DONE ===")
    print(json.dumps(results, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
