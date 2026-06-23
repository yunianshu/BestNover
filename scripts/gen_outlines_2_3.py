#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate ch2 + ch3 outlines via browser, writing results to a JSON file.
Runs to completion (background-safe). Verdict via docker logs.
"""
import sys, json, time, subprocess
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")
LOG = open("data/outline_gen_progress.jsonl", "a", encoding="utf-8")

PREMISES = {
    2: ("第二章「七秒的代价」。苏砚因连续私密读取付出代价：剧烈头痛、鼻血、短暂失明。他独自承受，对警局同事只字不提能力。"
        "陆鸢调取苏砚档案，发现他7岁前记忆完全空白、母亲十年前离奇死亡被列为意外——这与她师父殉职旧案似有隐秘关联，但她压下不报。"
        "案件推进：通过烧毁门禁卡复原，死者身份确认为「澜城神经科学研究所」研究员周某。胸针温热现象再现。"
        "本章把「能力的危险边界」与「失忆之谜」交织，强化苏砚的孤立感，陆鸢从怀疑转向谨慎关注。"),
    3: ("第三章「失忆的童年」。依据死者记忆中的地址线索，苏砚独自追查到一个被废弃的私人诊所旧址。"
        "他在残破档案中发现一份模糊的儿童神经实验记录，姓名栏被人为涂抹——直指自身失忆之谜。"
        "此时遭遇静默者的首次无声警告：诊所内出现专业级监控设备与一张只写「停止」的纸条。"
        "陆鸢以「人身保护」为由强行介入，两人被迫短暂合作，从对立走向有限互信。"
        "本章深化失忆主线、埋下静默者的存在，为后续能力失控(FS-003)蓄势。"),
}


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


def backend_log_since(seconds):
    try:
        out = subprocess.run(["docker", "logs", "novel-backend", "--since", f"{seconds}s"],
                             capture_output=True, text=True, timeout=30)
        return out.stdout + out.stderr
    except Exception as e:
        return f"LOGERR:{e}"


def drive_and_wait(ch):
    wb.navigate("http://localhost:3000/outlines")
    time.sleep(2)
    LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ch": ch, "step": "start"}) + "\n"); LOG.flush()
    set_input("2", "5"); set_input("1", str(ch)); set_textarea(PREMISES[ch])
    t0 = time.time()
    click_gen()
    deadline = time.time() + 600
    while time.time() < deadline:
        time.sleep(8)
        log = backend_log_since(int(time.time() - t0) + 30)
        for line in log.splitlines():
            if f"章节 {ch}" in line:
                if "通过, score" in line:
                    sc = line.split("score=")[-1].split(",")[0].strip() if "score=" in line else "?"
                    LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ch": ch, "verdict": "PASS", "score": sc, "log": line.strip()[:300]}) + "\n"); LOG.flush()
                    return ("PASS", sc)
                if "耗尽" in line and "门禁" in line:
                    LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ch": ch, "verdict": "GATE-FAIL", "log": line.strip()[:300]}) + "\n"); LOG.flush()
                    return ("GATE-FAIL", None)
        # also catch publish line that may use candidate form
        for line in log.splitlines():
            if "已发布 outline id=" in line and f"chapter={ch}," in log[max(0, log.find(line)-2000):log.find(line)+200]:
                pass
        print(".", end="", flush=True)
    LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ch": ch, "verdict": "TIMEOUT"}) + "\n"); LOG.flush()
    return ("TIMEOUT", None)


for ch in [2, 3]:
    v, sc = drive_and_wait(ch)
    LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ch": ch, "FINAL": v, "score": sc}) + "\n"); LOG.flush()
    print(f"\nch{ch}: {v} {sc}")
LOG.write(json.dumps({"t": time.strftime("%H:%M:%S"), "ALL_DONE": True}) + "\n"); LOG.close()
print("ALL DONE")
