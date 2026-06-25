#!/usr/bin/env python3
"""创建新项目(200章规模)+ bible(含"全书200章")+ 角色,为纯大纲端到端测试做准备。

用法: python setup_project_200.py
输出新 projectId。
"""
import json
import sys
import urllib.request

BASE = "http://localhost:8080"


def post(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        BASE + path, data=data,
        headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    # 1. 创建项目(style 里写明"全书200章",让大纲节拍校验感知规模)
    project = post("/api/projects", {
        "name": "星陨纪元(200章压测)",
        "genre": "科幻史诗",
        "style": "全书200章。星际殖民时代的科幻悬疑史诗,主角从边缘星系觉醒,逐步揭开'星陨'文明的真相。冷峻硬科幻基调,悬念层层递进,伏笔跨越百章。",
        "targetWords": 600000,
    })
    pid = project["id"]
    print(f"[OK] 创建项目 id={pid} name={project['name']}")

    # 2. bible:全书总纲(含"全书200章"+ 硬性规则锁)——大纲节拍校验的关键
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "core_setting",
        "title": "全书200章总纲+硬性规则锁(最高优先级)",
        "priority": 1,
        "isLocked": True,
        "content": (
            "【全书200章总纲 —— 每章大纲必须严格遵循本总纲,严禁偏离或重复其他章节事件。】\n\n"
            "全书200章,分四大卷:\n"
            "- 第一卷(第1-50章)觉醒篇:主角林远在边缘星系'暮云星'发现星陨遗迹,觉醒星陨之力,卷入殖民当局与反抗军的博弈。催化事件在第2章,卷中转折(midpoint)在第25章,卷末高潮(谷底)在第48章。\n"
            "- 第二卷(第51-100章)流亡篇:主角流亡至中立星带,建立同盟,揭开星陨文明的第一层真相。中点转折在第75章,谷底在第98章。\n"
            "- 第三卷(第101-150章)真相篇:深入星陨遗迹核心,真相逐层揭露,与昔日盟友决裂。中点第125章,谷底第148章。\n"
            "- 第四卷(第151-200章)终局篇:星陨之力觉醒完成,最终决战与文明抉择。终局高潮(finale)在第198-200章。\n\n"
            "硬性规则锁(全书不可变更):\n"
            "- 主角林远:男,28岁,暮云星矿工出身,星陨之力觉醒者(能力分5阶,逐卷进化)。\n"
            "- 反派苏赫:殖民当局'星渊局'局长,男,55岁,隐藏身份是星陨文明的后裔。\n"
            "- 关键伏笔:F001星陨核心(第1章埋,第100章半揭示,第200章全回收)、F002母亲遗物(第3章埋,第75章回收)、F003苏赫真实身份(第20章埋,第150章回收)。\n"
            "- 全书200章,每章约3000字,共约60万字。"
        ),
    })
    print(f"[OK] bible: 全书总纲")

    # 3. bible:世界观设定
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "world_setting",
        "title": "星陨文明世界观",
        "priority": 3,
        "isLocked": False,
        "content": (
            "星陨文明:5万年前消失的高维文明,留下遍布银河的'星陨遗迹'。遗迹内含星陨核心,"
            "能赋予接触者'星陨之力'(操控引力、读取记忆、空间折叠等,分5阶)。殖民当局'星渊局'"
            "秘密研究星陨技术,反抗军'暮光会'试图将其公之于众。科技水平:近未来星际殖民,"
            "FTL航行、脑机接口成熟,但星陨技术超出当前科学认知。"
        ),
    })
    print(f"[OK] bible: 世界观")

    # 4. 角色:主角林远
    post(f"/api/projects/{pid}/characters", {
        "name": "林远",
        "alias": "陨石",
        "roleType": "protagonist",
        "description": "28岁,男,暮云星矿工,黑发,左眼有星陨纹路(觉醒后显现)。沉默寡言,意志坚韧。",
        "personality": "冷静、内敛、重情义,但被触及底线时极具攻击性。",
        "motivation": "揭开母亲(星渊局研究员)10年前'意外'死亡的真相,保护身边人。",
        "secrets": "体内星陨核心是母亲临终植入;母亲的死与星渊局直接相关。",
    })
    print(f"[OK] 角色: 林远(主角)")

    # 5. 角色:反派苏赫
    post(f"/api/projects/{pid}/characters", {
        "name": "苏赫",
        "alias": "局长",
        "roleType": "antagonist",
        "description": "55岁,男,星渊局局长,银发,永远穿灰色制服。表面儒雅,实则冷酷。",
        "personality": "城府极深、理性至上,将人视为棋子,但有自己的文明使命感。",
        "motivation": "完成星陨文明的'复兴计划',不惜牺牲一代殖民者。",
        "secrets": "是星陨文明后裔,F003伏笔的核心。",
    })
    print(f"[OK] 角色: 苏赫(反派)")

    print(f"\n[DONE] 项目 {pid} 初始化完成,共 2 bible + 2 角色")
    print(f"下一步: POST /api/automation/start {{projectId:{pid},startChapterNo:1,chapterCount:200,outlineOnly:true}}")
    print(f"PID={pid}")
    return pid


if __name__ == "__main__":
    main()
