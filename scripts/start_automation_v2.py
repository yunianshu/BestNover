#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Drive automation page with React-correct select handling.

React <select> needs the _valueTracker reset trick to fire onChange into state.
"""
import sys, json, time
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")
START = int(sys.argv[1]) if len(sys.argv) > 1 else 1
COUNT = int(sys.argv[2]) if len(sys.argv) > 2 else 3
MODE = sys.argv[3] if len(sys.argv) > 3 else "draft"
PACK = sys.argv[4] if len(sys.argv) > 4 else "15"

wb.navigate("http://localhost:3000/automation")
time.sleep(3)


def react_set_select(select_index_in_group, option_value):
    """Set a <select> by index among all selects, firing React's onChange.
    Uses the valueTracker reset + native value setter + input event (React listens to input on select)."""
    code = (
        "(()=>{const sels=[...document.querySelectorAll('select')];"
        "const s=sels[%d];"
        "const opt=[...s.options].find(o=>o.value===%r||o.textContent.includes(%r));"
        "if(!opt) return 'OPT_NOTFOUND for '+%r;"
        "const setter=Object.getOwnPropertyDescriptor(window.HTMLSelectElement.prototype,'value').set;"
        "setter.call(s,opt.value);"
        "if(s._valueTracker) s._valueTracker.setValue('');"
        "s.dispatchEvent(new Event('input',{bubbles:true}));"
        "s.dispatchEvent(new Event('change',{bubbles:true}));"
        "return 'set '+s.name+'='+s.value;})()"
    ) % (select_index_in_group, option_value, option_value, option_value)
    return wb.evaluate(code)


def react_set_input_by_label(label_text, value):
    code = (
        "(()=>{const lab=[...document.querySelectorAll('label')].find(l=>l.textContent.trim()===%r);"
        "if(!lab) return 'LAB_NOTFOUND';"
        "const el=lab.parentElement.querySelector('input');if(!el) return 'NO_INPUT';"
        "const setter=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;"
        "setter.call(el,%r);"
        "if(el._valueTracker) el._valueTracker.setValue('');"
        "el.dispatchEvent(new Event('input',{bubbles:true}));"
        "el.dispatchEvent(new Event('change',{bubbles:true}));return el.value;})()"
    ) % (label_text, value)
    return wb.evaluate(code)


# Selects order on the page: [0]=project, [1]=contextPack, [2]=mode (after inputs rendered)
# Set project first so contextPack useEffect reloads packs
print("project=5 ->", react_set_select(0, "5"))
time.sleep(2)
print("pack ->", react_set_select(1, PACK))
time.sleep(1)
print("start ->", react_set_input_by_label("起始章节号", str(START)))
print("count ->", react_set_input_by_label("生成章数", str(COUNT)))
print("mode ->", react_set_select(2, MODE))
time.sleep(1)

# verify button enabled + React state via reading disabled attr
state = wb.evaluate("(()=>{const b=[...document.querySelectorAll('button')].find(x=>x.textContent.includes('开始自动创作'));return JSON.stringify({disabled:b?b.disabled:'NOBTN',btn:b?'found':'missing'})})()")
print("button state:", state)

click = wb.evaluate("(()=>{const b=[...document.querySelectorAll('button')].find(x=>x.textContent.includes('开始自动创作'));if(!b||b.disabled) return b?('DISABLED'):'NOTFOUND';b.click();return 'clicked'})()")
print("click:", click)
time.sleep(4)

job = wb.evaluate("(()=>{const m=document.body.innerText.match(/Job ID[:：]\\s*([A-Za-z0-9\\-]+)/);return m?m[1]:'NO_JOBID'})()")
print("JOB_ID:", job)
with open("data/automation_job.json", "w", encoding="utf-8") as f:
    json.dump({"jobId": job, "start": START, "count": COUNT, "mode": MODE, "ts": time.strftime("%H:%M:%S")}, f, ensure_ascii=False)
