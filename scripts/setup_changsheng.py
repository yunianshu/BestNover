#!/usr/bin/env python3
"""从 exp/novels6(《长生武道：虚空万界行》, Node系统产物) 导入世界/角色/力量体系,
建成第二个项目(2000章/10卷),用作与项目8并发生成的第二本。

读 exp/novels6/world.json + characters.json,转成 bible + characters POST 进系统。
力量体系=长生武道(魂界境→界主境→虚空境→混沌境→永恒境),与项目8的仙逆风不同。

用法: python scripts/setup_changsheng.py   (前置: backend 在 8080, exp/novels6 存在)
"""
import json, os, urllib.request

BASE = "http://localhost:8080"
SRC = os.path.join(os.path.dirname(__file__), "..", "exp", "novels6")


def post(path, body):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + path, data=data,
                                 headers={"Content-Type": "application/json; charset=utf-8"})
    with urllib.request.urlopen(req) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    world = json.load(open(os.path.join(SRC, "world.json"), encoding="utf-8"))
    chars = json.load(open(os.path.join(SRC, "characters.json"), encoding="utf-8"))
    ps = world.get("power_system", {})
    ladder = [lv["name"] for lv in ps.get("levels", []) if lv.get("name")]
    ladder_str = " → ".join(ladder)

    proj = post("/api/projects", {
        "name": "长生武道·虚空万界(2000章10卷)",
        "genre": "仙侠",
        "style": (
            "全书2000章，每卷200章，共10卷。仙侠/玄幻长篇,对标《长生武道：虚空万界行》。"
            "第三人称限知贴主角苏长空写;基调沉稳、苍茫、热血、孤勇。"
            "长逗号链式句,半文半白,战斗与虚空奇景写实磅礴。"
            "力量体系=长生武道(寿命即天赋),境界天梯单向递进,突破必有代价(寿元/天道排斥/虚空凶险),禁止天降外挂。"
            "严禁AI套话(就在这时/深吸一口气/眼中闪过一丝),严禁科幻现代词汇。"
        ),
        "targetWords": 6000000,
    })
    pid = proj["id"]
    print(f"[OK] 项目 id={pid} name={proj['name']}")

    # core_setting: 总纲 + 长生武道天梯
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "core_setting", "priority": 1, "isLocked": True,
        "title": "全书2000章10卷总纲 + 长生武道天梯(最高优先级·锁)",
        "content": (
            "【全书2000章,每卷200章,共10卷 —— 每卷自成完整节拍周期(catalyst→rising→midpoint→all_is_lost→finale),卷内 midpoint 约第100章、谷底约196-197、finale 198-200。】\n\n"
            "卷1-2(1-400) 魂界境篇:苏长空携魂界离故土入无尽虚空,魂界境初→巅峰,立足虚空。\n"
            "卷3-4(401-800) 界主境篇:界主境初→巅峰,掌控天地,卷入虚空势力博弈(虚空掠夺者联盟/天邪界主·邪无道)。全局中点约第800章。\n"
            "卷5-6(801-1200) 虚空境篇:虚空境初→巅峰,横渡虚空万界,触碰虚空最深秘密(虚空邪神·噬渊浮现)。至暗约第1000章。\n"
            "卷7-9(1201-1800) 混沌境篇:混沌境初→巅峰,与虚空邪神决战,长生武道推向极致。\n"
            "卷10(1801-2000) 永恒境篇:超越混沌境,永恒长生,虚空征途收束。finale 第1998-2000章。\n\n"
            f"【长生武道天梯 —— 单向递进,只能进阶】\n{ladder_str}\n"
            "每阶(初/中/高/巅峰)细分。突破必有代价:寿元极限/天道排斥/虚空凶险/因果,禁止天降外挂。\n"
            "力量载体:寿元(寿命即天赋)、魂界(识海中独立世界)、虚空能量、法则之力。世界规则:虚空风暴/虚空生物/维度裂缝/天道排斥。\n"
            "每章 power_progression 必须写明:{境界是否变化, from→to, 代价}。\n\n"
            "硬性规则锁(全书不可变更):\n"
            "- 主角苏长空:长生武道创立者,沉稳内敛、坚韧重情、关键时刻果决狠辣;魂界为其核心(可成长、可被觊觎),贯穿全书至永恒境。\n"
            "- 同伴:华善(生命之道古圣/团队灵魂)、姬雪潇(红颜知己/神凰转世)、战无双(战斗狂人/战将)、小金(灵宠/虚空寻宝鼠)。\n"
            "- 核心冲突:多方势力(虚空掠夺者联盟/天邪界主·邪无道/虚空邪神·噬渊)觊觎苏长空的魂界,长生武道 vs 虚空凶险的永恒征途。\n"
            "- 全书2000章,每章约3000字,共约600万字。"
        ),
    })
    print("[OK] bible: 总纲 + 长生武道天梯")

    # world_setting
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "world_setting", "priority": 3, "isLocked": False,
        "title": "无尽虚空·虚空万界世界观",
        "content": (
            f"世界:{world.get('world_name','无尽虚空')}。{world.get('world_description','')}\n"
            f"势力:{json.dumps(world.get('factions',[]),ensure_ascii=False)[:400]}\n"
            f"关键地点:{json.dumps(world.get('key_locations',[]),ensure_ascii=False)[:400]}\n"
            f"规则:{json.dumps(world.get('rules',[]),ensure_ascii=False)[:300]}\n"
            f"主题:{json.dumps(world.get('themes',[]),ensure_ascii=False)[:200]}"
        ),
    })
    print("[OK] bible: 世界观")

    # power_system (题材无关路径)
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "power_system", "priority": 2, "isLocked": True,
        "title": "长生武道体系(17阶天梯·数值锁定)",
        "content": (
            f"{ps.get('name','长生武道体系')}:{ps.get('description','寿命即天赋,寿元无限则天赋无限')}\n"
            f"境界天梯(单向递进,只能进阶):{ladder_str}\n"
            "突破必有代价(寿元极限/天道排斥/虚空凶险),禁止天降外挂。\n"
            "力量载体:寿元、魂界、虚空能量、法则之力。本章若涉及境界变化,power_progression 必须写明 from→to 与代价。\n"
            "currentRealm 字段取天梯17阶之一;未突破则沿用前值。"
        ),
    })
    print("[OK] bible: 长生武道体系(power_system)")

    # 角色: protagonist + companions + antagonists + key new_characters
    def add_char(o, role_type):
        if not isinstance(o, dict) or not o.get("name"):
            return
        post(f"/api/projects/{pid}/characters", {
            "name": o.get("name"),
            "alias": "",
            "roleType": role_type,
            "description": (o.get("description") or o.get("简介") or o.get("role") or "")[:300],
            "personality": (o.get("personality") or o.get("性格") or "")[:300],
            "motivation": (o.get("motivation") or o.get("动机") or "")[:300],
            "secrets": "",
        })

    add_char(chars.get("protagonist"), "protagonist")
    for c in (chars.get("companions") or []):
        add_char(c, "companion")
    for c in (chars.get("antagonists") or []):
        add_char(c, "antagonist")
    for c in (chars.get("new_characters") or [])[:4]:
        add_char(c, "supporting")
    print(f"[OK] 角色: 主角苏长空 + 同伴 + 反派 + 关键配角")

    print(f"\n[DONE] 项目 {pid}: 3 bible + 多角色 (长生武道·虚空万界, 2000章/10卷)")
    print(f"并发跑(第二个终端): python scripts/longrun_watchdog.py --project {pid} --total 2000 --batch 50 --poll 120")
    print(f"PID={pid}")
    return pid


if __name__ == "__main__":
    main()
