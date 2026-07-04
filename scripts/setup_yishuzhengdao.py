#!/usr/bin/env python3
"""从 projects/novels5(《以书证道：书生亦可武道通神》, Node系统产物) 导入世界/角色/力量体系,
建成儒武双修仙侠项目(2000章/10卷),用作与项目8(仙逆风)、项目11(长生武道)并发生成的第三本。

读 projects/novels5/world.json + characters.json,转成 bible + characters POST 进系统。
力量体系=儒武双修·以文入武道(文气+真气,知行合一),境界天梯13阶单向递进
(一境书生→二境启灵→...→十二境至圣→十三境道法自然),与项目8纯修真、项目11长生武道不同。

用法: python scripts/setup_yishuzhengdao.py   (前置: backend 在 8080, projects/novels5 存在)
"""
import json, os, urllib.request

BASE = "http://localhost:8080"
SRC = os.path.join(os.path.dirname(__file__), "..", "projects", "novels5")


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
        "name": "以书证道·儒武通神(2000章10卷)",
        "genre": "仙侠",
        "style": (
            "全书2000章，每卷200章，共10卷。仙侠儒武长篇,对标《以书证道：书生亦可武道通神》。"
            "第三人称限知贴主角顾长安写;基调沉稳、清正、热血、孤勇,文气与剑意交织、诗词化杀伐。"
            "长逗号链式句(句均50-60字),半文半白,书院论道与战场杀伐写实磅礴。"
            "力量体系=儒武双修·以文入武道(文气主神魂/真气主攻伐,知行合一),境界天梯13阶单向递进,"
            "突破必有代价(天劫/心魔/业力/资源枯竭),禁止天降外挂。"
            "严禁AI套话(就在这时/深吸一口气/眼中闪过一丝),严禁科幻、现代词汇。"
        ),
        "targetWords": 6000000,
    })
    pid = proj["id"]
    print(f"[OK] 项目 id={pid} name={proj['name']}")

    # core_setting: 10卷总纲 + 儒武13境天梯(节拍按卷循环的关键)
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "core_setting", "priority": 1, "isLocked": True,
        "title": "全书2000章10卷总纲 + 儒武天梯(最高优先级·锁)",
        "content": (
            "【全书2000章,每卷200章,共10卷 —— 每卷自成完整节拍周期(catalyst→rising→midpoint→all_is_lost→finale),卷内 midpoint 约第100章、谷底约196-197、finale 198-200。】\n\n"
            "卷1 凡儒觉醒(1-200):一境书生→三境养气。江南清河县→青云书院。寒门书生顾长安体弱不能修武,荒山古刹偶得《浩然正气诀》残篇,以文入武初踏修行。催化第2章,中点第100章,谷底第196章。\n"
            "卷2 书院崛起(201-400):四境明理→五境聚元。青云书院。拜入书院外门,以惊人天赋惊动儒门高层,书院大比击败众天才一鸣惊人,结识苏锦瑟/沈墨白,初遇万魔教挑衅。中点第300章,谷底第396章。\n"
            "卷3 笔剑之道(401-600):六境通脉。天剑宗·剑冢山。领悟'以笔为剑、以墨为锋',剑道与文道相融,战力飙升。中点第500章,谷底第596章。\n"
            "卷4 儒门秘境(601-800):七境化神。儒门秘境·圣贤遗迹。七十二圣贤虚影考验,获完整儒道传承线索,知《万古儒武经》全本藏于遗迹深处需圣贤境方可取。中点第700章,谷底第796章。【全局中点约第800章】\n"
            "卷5 文心通神(801-1000):八境天人。中州皇城·天元帝都。以文会友以武服人,名动天下,揭露万魔教血祭天下阴谋,被列为必杀目标遭多次刺杀。中点第900章,谷底第996章。【全局至暗约第1000章】\n"
            "卷6 太虚传承(1001-1200):八境巅峰→九境宗师。太虚仙宫·缥缈峰。至暗逃亡得太虚仙宫相救,获上古仙法传承,突破宗师境成天元一流强者。中点第1100章,谷底第1196章。\n"
            "卷7 诛魔联盟(1201-1400):九境宗师。联合武道圣地联盟/青云书院/儒门七十二贤组诛魔联盟,连败万魔教十二殿殿主。中点第1300章,谷底第1396章。\n"
            "卷8 圣贤证道(1401-1600):十境圣贤。昆仑废墟。被魔道枭尊击入昆仑废墟,绝境中获上古天地大劫真相与昆仑仙宗完整传承,融合儒武两道与上古仙法,突破圣贤境震惊天下。中点第1500章,谷底第1596章。\n"
            "卷9 至圣对决(1601-1800):十一境大圣。与魔道枭尊·文道叛徒终极对决,真相全揭,复仇与情执兑现。中点第1700章,谷底第1796章。\n"
            "卷10 道法自然(1801-2000):十二境至圣→十三境道法自然。以亲手著作《儒武天鉴》证道,超越至圣,成天元史第二人达道法自然境,打开世界壁垒飞升高位面。finale 第1998-2000章。\n\n"
            f"【儒武双修天梯 —— 单向递进,只能进阶】\n{ladder_str}\n"
            "每阶细分。突破必有代价:天劫/心魔/业力/资源枯竭,禁止天降外挂、禁止无脑碾压同级以上。\n"
            "力量载体:文气(读书悟道所得,主神魂/肉身强度/真气纯度)、真气(淬体所得,主攻伐/真气量)、文胆/笔意/文心(高阶儒道凝聚)、道心。世界规则:天劫、因果业力、境界压制、气运流转、世界有界。\n"
            "每章 power_progression 必须写明:{境界是否变化, from→to, 代价}。\n\n"
            "硬性规则锁(全书不可变更):\n"
            "- 主角顾长安:男,20岁开篇,江南清河县寒门书生世家,父早逝与母相依;体弱不能修武被讥'百无一用是书生',偶得《浩然正气诀》残篇开启以文入武;外温文尔雅内坚韧如磐石,过目不忘、浩然正气百邪不侵。贯穿全书至道法自然境。\n"
            "- 核心法宝《浩然正气诀》残篇:上古儒道大能遗留,以文气养真气、以知识悟武学,来历成谜(关联上古儒道消失之谜),贯穿全书到结局(F001,长线,禁止前30章[收])。\n"
            "- 上古儒道消失之谜:天地大劫导致传承断绝,《万古儒武经》全本藏于圣贤遗迹深处需圣贤境方可取,分三层回收(卷2末/卷4/卷8)(F002)。\n"
            "- 红颜苏锦瑟(武道世家千金,因诗结缘,独立要强)、挚友沈墨白(同科进士,肝胆相照)。\n"
            "- 核心反派:魔道枭尊·厉万邪(中BOSS,妄图魔道独尊)、文道叛徒孔孟达(核心反派,同门师叔投靠域外天魔)、天道意志·天罚之眼(终极BOSS,天道法则本身出问题欲毁灭重塑世界)。\n"
            "- 全书2000章,每章约3000字,共约600万字。"
        ),
    })
    print("[OK] bible: 10卷总纲 + 儒武天梯")

    # world_setting
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "world_setting", "priority": 3, "isLocked": False,
        "title": "天元世界·儒武双修世界观",
        "content": (
            f"世界:{world.get('world_name','天元世界')}。{world.get('world_description','')}\n"
            f"势力:{json.dumps([f.get('name','') for f in world.get('factions',[])],ensure_ascii=False)}\n"
            f"关键地点:{json.dumps([l.get('name','') for l in world.get('key_locations',[])],ensure_ascii=False)}\n"
            f"规则:{json.dumps(world.get('rules',[]),ensure_ascii=False)[:600]}\n"
            f"主题:{json.dumps(world.get('themes',[]),ensure_ascii=False)[:300]}"
        ),
    })
    print("[OK] bible: 世界观")

    # power_system (题材无关路径·锁)
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "power_system", "priority": 2, "isLocked": True,
        "title": "儒武双修体系(13阶天梯·数值锁定)",
        "content": (
            f"{ps.get('name','儒武双修·以文入武道')}:{ps.get('description','文气+真气,知行合一')}\n"
            f"境界天梯(单向递进,只能进阶):{ladder_str}\n"
            "突破必有代价(天劫/心魔/业力/资源枯竭),禁止天降外挂、禁止无脑碾压同级以上。\n"
            "力量载体:文气(主神魂/肉身强度/真气纯度)、真气(主攻伐/真气量)、文胆/笔意/文心、道心。\n"
            "本章若涉及境界变化,power_progression 必须写明 from→to 与代价;不得凭空突破或越阶。\n"
            "currentRealm 字段取天梯13阶之一;未突破则沿用前值。"
        ),
    })
    print("[OK] bible: 儒武双修体系(power_system)")

    # 角色: protagonist + mentors + 关键supporting + antagonists
    def add_char(name, role_type, desc, personality, motivation, secrets=""):
        if not name:
            return
        post(f"/api/projects/{pid}/characters", {
            "name": name, "alias": "", "roleType": role_type,
            "description": (desc or "")[:300],
            "personality": (personality or "")[:300],
            "motivation": (motivation or "")[:300],
            "secrets": secrets or "",
        })

    pro = chars.get("protagonist", {})
    add_char(
        pro.get("name", "顾长安"), "protagonist",
        desc=(pro.get("background", "") + " " + pro.get("initial_power", "")),
        personality=pro.get("personality", ""),
        motivation=";".join(pro.get("motivations", []) or []),
        secrets="偶得《浩然正气诀》残篇,关联上古儒道消失之谜(F001)。",
    )
    # 师长
    for m in (chars.get("mentors") or [])[:2]:
        add_char(m.get("name"), "supporting",
                 desc=m.get("type", "") + " " + m.get("relationship_with_protagonist", ""),
                 personality=m.get("personality", ""),
                 motivation=m.get("relationship_with_protagonist", ""))
    # 关键同伴/红颜(取前2:苏锦瑟、沈墨白)
    key_support = {"苏锦瑟": "love_interest", "沈墨白": "companion"}
    for s in (chars.get("supporting_characters") or []):
        if s.get("name") in key_support:
            add_char(s.get("name"), key_support[s["name"]],
                     desc=s.get("role", "") + " " + s.get("significance", ""),
                     personality=s.get("personality", ""),
                     motivation=s.get("significance", ""))
    # 反派(取关键3个)
    key_anti = ["魔道枭尊厉万邪", "文道叛徒孔孟达", "天道意志·天罚之眼"]
    for a in (chars.get("antagonists") or []):
        if a.get("name") in key_anti:
            add_char(a.get("name"), "antagonist",
                     desc=a.get("tier", "") + " " + a.get("power_level", ""),
                     personality=a.get("motivation", ""),
                     motivation=a.get("motivation", ""))
    print(f"[OK] 角色: 顾长安(主角) + 师长 + 同伴/红颜 + 反派")

    print(f"\n[DONE] 项目 {pid}: 3 bible + 多角色 (以书证道·儒武通神, 2000章/10卷)")
    print(f"后台跑大纲(第二个终端): python scripts/longrun_watchdog.py --project {pid} --total 2000 --batch 50 --poll 60")
    print(f"PID={pid}")
    return pid


if __name__ == "__main__":
    main()
