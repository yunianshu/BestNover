#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Drive the automation page (localhost:3000/automation) via browser to start a generation batch.
Proves the web flow end-to-end: select project/contextpack, set range+mode, click start.
Then writes the returned jobId to a file for monitoring.
"""
import sys, json, time
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")

# Args: startChapter chapterCount mode
START = int(sys.argv[1]) if len(sys.argv) > 1 else 1
COUNT = int(sys.argv[2]) if len(sys.argv) > 2 else 3
MODE = sys.argv[3] if len(sys.argv) > 3 else "draft"
PACK = sys.argv[4] if len(sys.argv) > 4 else "15"   # context pack id

wb.navigate("http://localhost:3000/automation")
time.sleep(3)


def set_select_by_options(which, target_text):
    # which: 'project'|'pack'|'mode' — pick by first matching options
    # We set by index of the option matching target_text.
    code = (
        "(()=>{const sels=[...document.querySelectorAll('select')];"
        "const map=[];sels.forEach((s,i)=>map.push({i,opts:s.options?[...s.options].map(o=>o.text):[]}));"
        "return JSON.stringify(map)})()"
    )
    res = json.loads(wb.evaluate(code) or "[]")
    # find select containing target_text in its options
    for s in res:
        for o in s["opts"]:
            if target_text in str(o):
                idx = s["opts"].find(o) if isinstance(s["opts"], str) else None
                # set value to that option
                code2 = (
                    "(()=>{const sels=[...document.querySelectorAll('select')];"
                    "const s=sels[%d];"
                    "const opt=[...s.options].find(o=>o.textContent.includes(%r));"
                    "if(!opt) return 'OPT_NOTFOUND';"
                    "const setter=Object.getOwnPropertyDescriptor(window.HTMLSelectElement.prototype,'value').set;"
                    "setter.call(s,opt.value);s.dispatchEvent(new Event('change',{bubbles:true}));"
                    "return s.value;})()"
                ) % (s["i"], target_text)
                return wb.evaluate(code2)
    return "SEL_NOTFOUND"


def set_input_by_label(label_text, value):
    code = (
        "(()=>{const labels=[...document.querySelectorAll('label')];"
        "const lab=labels.find(l=>l.textContent.trim()===%r);"
        "if(!lab) return 'LAB_NOTFOUND';"
        "let el=lab.parentElement.querySelector('input');"
        "if(!el) return 'NO_INPUT';"
        "const setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
        "setter.call(el,%r);el.dispatchEvent(new Event('input',{bubbles:true}));"
        "el.dispatchEvent(new Event('change',{bubbles:true}));return el.value;})()"
    ) % (label_text, value)
    return wb.evaluate(code)


print("select project 七秒记忆 ->", set_select_by_options("project", "七秒记忆"))
time.sleep(1)
# context pack: select option containing '项目5' or the pack for ch1
print("select contextpack ->", set_select_by_options("pack", "项目5"))
time.sleep(1)
print("set startChapter ->", set_input_by_label("起始章节号", str(START)))
print("set chapterCount ->", set_input_by_label("生成章数", str(COUNT)))
print("set mode ->", set_select_by_options("mode", "初稿" if MODE == "draft" else "润色"))
time.sleep(1)

# click start button
click = wb.evaluate("(()=>{const b=[...document.querySelectorAll('button')].find(x=>x.textContent.includes('开始自动创作'));if(!b) return 'NOTFOUND';b.click();return 'clicked'})()")
print("click start ->", click)
time.sleep(3)

# read jobId from the status card
status = wb.evaluate("(()=>{const t=document.body.innerText;const m=t.match(/Job ID[:：]\\s*([A-Za-z0-9\\-]+)/);return m?m[1]:t.slice(-400)})()")
print("JOB_ID/STATUS:", status)
# persist
with open("data/automation_job.json", "w", encoding="utf-8") as f:
    json.dump({"jobId": status if status and len(status) < 60 else None,
               "start": START, "count": COUNT, "mode": MODE,
               "raw": str(status)[:600], "ts": time.strftime("%H:%M:%S")}, f, ensure_ascii=False)
print("written data/automation_job.json")
