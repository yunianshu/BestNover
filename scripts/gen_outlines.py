#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate chapter outlines via browser-driven new flow (revised, self-consistent premises).

The earlier ch1 premise failed the 8.5 gate twice: reviewer flagged a core contradiction
("能力是都市传说" vs "当众展示"). Revised to keep the ability secret/triggered privately,
with 陆鸢 discovering it事后 via surveillance. This keeps world-bible consistency.
"""
import sys, json, time
sys.path.insert(0, "scripts")
from webbridge import WB

wb = WB("qimiao")

CHAPTERS = [
    (1,
     "第一章「码头浮尸」(catalyst)。雨夜，澜城旧码头发现一具身份不明的男尸。法医苏砚独自在解剖室验尸，"
     "下意识握住母亲遗留的银质胸针求平静。无人在场时，他触碰死者颅部，私密触发「七秒」能力，"
     "读取到死者临终残响：一双金丝眼镜、一句「封存」、以及一枚闭口人形符号——但这能力对外始终是都市传说，"
     "苏砚从未公开。刑警陆鸢奉命监视苏砚，事后通过解剖室监控发现苏砚的异常停顿，心生疑窦，但无实证。"
     "线索：死者口袋有一张烧毁半截的生物实验室门禁卡。钩子：苏砚深夜独坐办公室，强装镇定后无法抑制地回想母亲，"
     "握住胸针时发现胸针温热、纹路与死者记忆中的符号暗合。情绪弧：发现符号→震惊→联想母亲→认知动摇→孤独执念。"),
    (2,
     "第二章「七秒的代价」。苏砚因连续私密读取付出代价：剧烈头痛、鼻血、短暂失明。他独自承受，对警局同事只字不提能力。"
     "陆鸢调取苏砚档案，发现他7岁前记忆完全空白、母亲十年前离奇死亡被列为意外——这与她师父殉职旧案似有隐秘关联，但她压下不报。"
     "案件推进：通过烧毁门禁卡复原，死者身份确认为「澜城神经科学研究所」研究员周某。胸针温热现象再现。"
     "本章把「能力的危险边界」与「失忆之谜」交织，强化苏砚的孤立感，陆鸢从怀疑转向谨慎关注。"),
    (3,
     "第三章「失忆的童年」。依据死者记忆中的地址线索，苏砚独自追查到一个被废弃的私人诊所旧址。"
     "他在残破档案中发现一份模糊的儿童神经实验记录，姓名栏被人为涂抹——直指自身失忆之谜。"
     "此时遭遇静默者的首次无声警告：诊所内出现专业级监控设备与一张只写「停止」的纸条。"
     "陆鸢以「人身保护」为由强行介入，两人被迫短暂合作，从对立走向有限互信。"
     "本章深化失忆主线、埋下静默者的存在，为后续能力失控(FS-003)蓄势。"),
]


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


def gen_one(ch, premise):
    wb.navigate("http://localhost:3000/outlines")
    time.sleep(2)
    print(f"[ch{ch}] set projectId(5) ->", set_input("2", "5"))
    print(f"[ch{ch}] set chapterNo({ch}) ->", set_input("1", str(ch)))
    print(f"[ch{ch}] set premise len ->", set_textarea(premise))
    print(f"[ch{ch}] click generate ->", click_gen())
    # The endpoint is synchronous and long (2 rounds x 2 candidates). The frontend may show
    # a transient 500 (proxy/timeout) but the backend keeps running. Poll backend via API.
    deadline = time.time() + 600
    while time.time() < deadline:
        time.sleep(10)
        # check if a FINAL outline for this chapter exists via the (stub) list -> fallback: poll log-less by UI
        txt = wb.evaluate("(()=>{const e=document.querySelector('[class*=\"destructive\"]');"
                          "const body=document.body.innerText;return JSON.stringify({err:e?e.textContent:'',tail:body.slice(-700)})})()")
        try:
            d = json.loads(txt) if isinstance(txt, str) else {}
        except Exception:
            d = {}
        tail = d.get("tail", "")
        err = d.get("err", "")
        if "评分" in tail or "大纲 ID" in tail or "已过审" in tail or "success" in tail.lower():
            print(f"[ch{ch}] RESULT:", tail); return "OK"
        if ("耗尽" in tail or "未通过" in tail) and "赛马生成中" not in tail:
            print(f"[ch{ch}] GATE FAILED:", tail); return "FAIL"
        if err and "失败" in err and "赛马" not in body_get_loading():
            # only treat persistent err as fail
            pass
        print(".", end="", flush=True)
    print(f"[ch{ch}] TIMEOUT")
    return "TIMEOUT"


def body_get_loading():
    return wb.evaluate("(()=>document.body.innerText.includes('赛马生成中')?'LOADING':'DONE')()") or ""


def main():
    results = {}
    for ch, premise in CHAPTERS:
        results[ch] = gen_one(ch, premise)
        print()
    print("=== SUMMARY ===", json.dumps(results, ensure_ascii=True))


if __name__ == "__main__":
    main()
