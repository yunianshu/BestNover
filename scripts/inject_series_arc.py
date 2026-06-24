#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Inject a MASTER 20-chapter series outline + locked rules as a bible section.
Forces every chapter outline/writer to see the global plan with distinct per-chapter
events and locked plot rules (SC-07, mother identity), killing repetition/contradiction.
Highest-leverage fix: no code change, just content injected into the context every chapter sees.
"""
import json, urllib.request

BASE = "http://localhost:8080/api"
PID = 5

bibles = json.loads(urllib.request.urlopen(f"{BASE}/projects/{PID}/bible").read().decode("utf-8"))
if any(b.get("sectionType") == "series_arc_master" for b in bibles):
    print("series_arc_master already exists; skipping")
    raise SystemExit(0)

MASTER = (
    "【全书20章总纲 —— 每章大纲与正文必须严格遵循本表，禁止偏离或重复其他章事件】\n\n"
    "▍硬性规则锁(全书不可变更)：\n"
    "- 主角苏砚：男，32岁法医，七秒能力者(每日3次上限、只读死者脑)。\n"
    "- 母亲苏黎：研究员，2016年(十年前)被静默者灭口，官方定性「意外」；遗物银质半开梅花胸针(内置记忆存储器)。\n"
    "- SC-07：是母亲苏黎的【实验体编号】(不是倒计时！不是苏砚的编号！全书统一此定义)。\n"
    "- 静默者：掩盖并垄断记忆技术的地下组织，信奉「遗忘即秩序」。\n"
    "- 故事时间：2026年澜城。\n\n"
    "▍每章唯一事件(禁止跨章重复同类事件)：\n"
    "第1章【开篇】码头浮尸→苏砚私密触发七秒读取→碎片:金丝眼镜男/「封存」/闭口人形符号；陆鸢通过监控发现异常。埋:胸针温热、苏砚失忆。\n"
    "第2章【代价升级】连续读取致鼻血/短暂失明；烧毁门禁卡复原→死者=神经科学研究所研究员周某；陆鸢调档发现苏砚7岁前记忆空白。陆鸢首次正面接触苏砚。\n"
    "第3章【追查诊所】依死者记忆地址→废弃私人诊所；发现被涂抹姓名的儿童神经实验记录；遭遇静默者首次无声警告；陆鸢以保护之名介入，两人建立有限合作。\n"
    "第4章【胸针真相一】苏砚细查胸针→发现SC-07刻字=母亲实验体编号；陆鸢发现苏黎2016死亡无尸检。两人首次遭遇匿名威胁短信+黑色面包车。(此后不再重复查胸针)\n"
    "第5章【诊所遇袭】苏砚独自返诊所→被蒙面人袭击→触碰袭击者读取七秒→碎片:地下实验室入口+母亲被绑。陆鸢救他到安全屋。信任正式建立。(此后不再重复遇袭读取)\n"
    "第6章【地下实验室】两人重返诊所地下室→隐蔽通道+刻闭口符号的金属门→门后神经干扰源致苏砚剧烈头痛。贺知行首次以知情者身份现身，标注「提前收网」。\n"
    "第7章【贺知行摊牌】贺知行主动揭露:母亲苏黎是SC-07实验体、被静默者灭口、苏砚幼年失忆与早期记忆植入有关。【母亲真相一次性揭露，后续章节禁止再重复此揭露】\n"
    "第8章【证据获取】依据贺知行线索，潜入静默者外围据点(数据档案室)→获取部分SC实验数据，证实苏砚7岁前记忆被植入。(本章完成证据获取)\n"
    "第9章【静默者反击】静默者派专业杀手追杀；追逐战中陆鸢为掩护苏砚受重伤(中弹)，苏砚能力逼近上限。\n"
    "第10章【能力失控·中点】苏砚医院守护昏迷陆鸢时，对一具新死者读取，能力首次失控→读取到「第8秒」残留(暗示记忆可植入活体)。【全书midpoint】\n"
    "第11章【转入暗战】陆鸢苏醒休养；苏砚独自追查，结识线人「摆钟」(贺知行暗线)，发现静默者在市政系统有内应。\n"
    "第12章【内应暴露】通过摆钟线索锁定市政档案科科员=静默者内应；设计取证险些暴露，靠贺知行斡旋脱身。\n"
    "第13章【记忆植入证据】潜入静默者第二个据点(记忆植入实验室)→找到完整SC-07档案+苏砚自身被植入记忆的原始记录。【苏砚身世真相一次性坐实】\n"
    "第14章【钟楼对决】贺知行约苏砚在旧城钟楼，揭露自己也是早期SC项目边缘参与者、一直暗中保护苏砚；二人深度结盟。静默者包围钟楼，二人突围。\n"
    "第15章【符号网络】分析闭口人形符号→发现是静默者全国据点地理标记网，锁定其总部坐标(澜城地下)。\n"
    "第16章【陆鸢归队】陆鸢伤愈归队，三人(苏砚/陆鸢/贺知行)组成临时同盟，制定突袭静默者总部计划。\n"
    "第17章【突袭准备】搜集装备、确认总部结构图(三层)、分配任务。苏砚能力强化训练(突破至4次，代价左眼暂时失明)。\n"
    "第18章【突袭外围】三人突入总部外围研究区→激战、解救多名被囚实验体(含儿童)。\n"
    "第19章【突袭核心】苏砚独自突入核心区→直面静默者首领「回声」。回声企图对苏砚二次植入记忆控制他；苏砚靠母亲胸针中的记忆存储器(母亲临终真言)清醒，反击。\n"
    "第20章【终局】苏砚击败回声，静默者总部被警方捣毁。母亲苏黎死亡真相公之于众，记忆技术被公开监管。苏砚接纳被植入的部分、以真实自我继续生活。【主线闭环+核心伏笔全部兑现】"
)

body = json.dumps({
    "sectionType": "series_arc_master",
    "title": "全书20章总纲+硬性规则锁(最高优先级,每章必须遵循)",
    "content": MASTER, "priority": 100, "isLocked": True
}, ensure_ascii=False).encode("utf-8")
req = urllib.request.Request(f"{BASE}/projects/{PID}/bible", data=body,
                             headers={"Content-Type": "application/json"}, method="POST")
r = json.loads(urllib.request.urlopen(req).read().decode("utf-8"))
print("added series_arc_master bible:", r.get("id"))
