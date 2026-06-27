#!/usr/bin/env python3
"""创建仙侠(对标《仙逆》DNA)项目 + bible(含修真境界天梯) + 角色,为仙侠长篇生成做准备。

与 setup_project_200.py 同构,但题材=仙侠。把"修真境界体系/文风/双主线"写进 bible,
在 P0(清 main.py 硬编码)完成后即可用 outlineOnly 做首弧大纲压测;
P1(CultivationValidator)落地前,先靠 OutlineStructureValidator 的"power_progression 不得为空"
+ 节拍校验兜底。

用法: python setup_xianxia_xianni.py
输出新 projectId。前置: backend 在 http://localhost:8080。

对标而非抄袭: 全部使用原创命名(沈砚/青玄宗/墨色残印/苏挽笙),复刻的是《仙逆》的结构 DNA,
不是原文与专有名词(王林/天逆珠/恒岳派/李慕婉)。
"""
import json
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
    # 1. 项目: genre=仙侠, style 写明全书规模 + 文风(会进 deai 的 style_profile)
    project = post("/api/projects", {
        "name": "墨印仙途(仙逆风·200章首弧)",
        "genre": "仙侠",
        "style": (
            "全书200章(首弧压测)。仙侠冷峻长篇,对标《仙逆》DNA。第三人称限知贴主角写,"
            "基调冷、苦、孤、忍、执;长逗号链式句(句均50-60字),半文半白,动作写实有痛感。"
            "对话简短带潜台词,修道人用半文言。修真境界天梯单向递进,突破必有代价(天劫/心魔/资源),"
            "禁止天降外挂。严禁AI套话(就在这时/深吸一口气/眼中闪过一丝),严禁科幻、西幻词汇。"
        ),
        "targetWords": 600000,
    })
    pid = project["id"]
    print(f"[OK] 创建项目 id={pid} name={project['name']}")

    # 2. bible - 全书总纲 + 修真境界天梯(最高优先级,锁定) ← 节拍校验 + power_progression 兜底的关键
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "core_setting",
        "title": "全书200章总纲 + 修真境界天梯(最高优先级·锁)",
        "priority": 1,
        "isLocked": True,
        "content": (
            "【全书200章总纲 —— 每章大纲必须严格遵循,严禁偏离或重复他章事件。】\n\n"
            "全书200章,分四卷(每卷=一个境界阶段+一个地域,卷内一个完整节拍周期):\n"
            "- 第一卷(1-50)离乡入道篇: 山村少年沈砚被测灵根,入青玄宗为记名弟子,偶得神秘'墨色残印'(F001,第8章埋,长线),全家突遭灭门(catalyst 第2章, midpoint 第25章, 谷底第48章)。\n"
            "- 第二卷(51-100)复仇蛰伏篇: 流亡修真海边缘,以残印秘术淬炼神识,结丹,逐个清算灭门仇人。中点第75章, 谷底第98章。\n"
            "- 第三卷(101-150)真相篇: 深入域外遗迹,揭残印来历第一层,与昔日盟友决裂。中点第125章, 谷底第148章。\n"
            "- 第四卷(151-200)踏天篇: 元婴大成,残印觉醒,最终决战与道之抉择。finale 第198-200章。\n\n"
            "【修真境界天梯 —— 单向递进,只能进阶;重伤跌境必须先在伏笔台账登记。】\n"
            "凝气 → 筑基 → 结丹 → 元婴 → 化神 → 婴变 → 问鼎 → 窥涅 → 净涅 → 碎涅 → 天尊 → 踏天。\n"
            "- 每阶分初/中/后/大圆满四境。\n"
            "- 突破(进阶)必有代价: 天劫/心魔/资源枯竭/因果反噬,禁止无脑开挂、禁止天降外挂。\n"
            "- 力量载体词: 神识、元神、灵气、功法、法宝、飞剑、丹药、符箓。\n"
            "- 世界规则词: 天劫、因果、轮回、心魔、夺舍、坐化、雷劫。\n"
            "- 每章 power_progression 必须写明: {境界是否变化, from→to, 代价}。\n\n"
            "硬性规则锁(全书不可变更):\n"
            "- 主角沈砚: 男,16岁开篇,山村木匠之子,资质平庸却意志极坚,得'墨色残印'后走上修真。\n"
            "- 核心法宝'墨色残印': 来历成谜,可吞噬/炼化万物,滴露疗伤,贯穿全书到结局(F001)。\n"
            "- 灭门仇人(反派): 第2卷起逐步揭露,灭门真相分三层回收。\n"
            "- 情执对象苏挽笙: 第1卷末登场,其魂魄/生死是中后期主角执念,直通结局。\n"
            "- 全书200章,每章约3000字,共约60万字。"
        ),
    })
    print("[OK] bible: 总纲 + 境界天梯")

    # 3. bible - 世界观
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "world_setting",
        "title": "修真世界观(青玄域)",
        "priority": 3,
        "isLocked": False,
        "content": (
            "地理层级: 凡人国度(赵风国)→ 修真宗门林立的'青玄域'→ 辽阔'修真海'→ 域外星域→ 罗天界→ 联盟星域。"
            "越往外灵气越浓、修士越强、规矩越冷酷('凡人的生死与我等修道之人何干')。\n"
            "宗门: 青玄宗(主角起源,中小门派,正趋没落,需大量收凡人弟子)、血煞门(敌对)、散修联盟。\n"
            "灵气与修炼: 吐纳天地灵气淬炼神识与肉身;高阶修士元神出窍、夺舍重生;每跨一大境界必渡天劫。\n"
            "功法/法宝/丹药: 修士依功法修炼,法宝与飞剑是战力核心,丹药辅助突破与疗伤。"
        ),
    })
    print("[OK] bible: 世界观")

    # 3b. bible - 能力/境界系统(power_system 段,题材无关路径)
    #     ContextPackService 会把此段原样注入上下文包的"能力系统规则"区,
    #     作为正文写作的数值/规则锁定(非"七秒"项目不会再被注入伪造的每日3次约束)。
    post(f"/api/projects/{pid}/bible", {
        "sectionType": "power_system",
        "title": "修真境界系统(数值锁定·题材无关路径)",
        "priority": 2,
        "isLocked": True,
        "content": (
            "境界天梯(单向递进,只能进阶;重伤跌境必须先登记伏笔): "
            "凝气→筑基→结丹→元婴→化神→婴变→问鼎→窥涅→净涅→碎涅→天尊→踏天,每阶分初/中/后/大圆满。"
            "突破(进阶)必有代价:天劫/心魔/资源枯竭/因果反噬,禁止天降外挂、禁止无脑碾压同级以上。"
            "力量载体:神识(随境界外放范围递增)、元神、灵气、功法、法宝、飞剑、丹药、符箓。"
            "本章若涉及境界变化,power_progression 必须写明 from→to 与代价;不得凭空突破或越阶。"
        ),
    })
    print("[OK] bible: 境界系统(power_system)")

    # 4. 角色 - 主角沈砚
    post(f"/api/projects/{pid}/characters", {
        "name": "沈砚",
        "alias": "阿砚",
        "roleType": "protagonist",
        "description": "16岁,男,赵风国山村木匠之子,黑瘦,眼神沉静而执拗。资质平庸,得墨色残印后踏上修真。",
        "personality": "沉默寡言、隐忍坚毅、心思缜密;重情义,被触及底线时冷酷果决。基调:冷、苦、孤、忍、执。",
        "motivation": "短期:查清并复仇全家灭门之仇;长期:逆天复活苏挽笙、勘破墨色残印来历。",
        "secrets": "体内墨色残印来历成谜,与某个远古陨落的修道文明有关(F001)。",
    })
    print("[OK] 角色: 沈砚(主角)")

    # 5. 角色 - 反派(灭门主谋,身份逐步揭露)
    post(f"/api/projects/{pid}/characters", {
        "name": "滕寒",
        "alias": "血煞长老",
        "roleType": "antagonist",
        "description": "外貌儒雅的中年修士,血煞门元婴长老。为夺取墨色残印线索灭沈家满门。",
        "personality": "城府极深、视凡人蝼蚁、为达目的不择手段,但修真路上自有其道心。",
        "motivation": "集齐残印碎片以突破婴变,延寿避劫。",
        "secrets": "其师门与墨色残印的远古文明有因果,灭门只是局的一环(F003)。",
    })
    print("[OK] 角色: 滕寒(反派)")

    # 6. 角色 - 情执对象
    post(f"/api/projects/{pid}/characters", {
        "name": "苏挽笙",
        "alias": "挽笙",
        "roleType": "love_interest",
        "description": "青玄宗同门师姐,清冷出尘,资质极高。与沈砚相识于微时,是其修真路上唯一暖色。",
        "personality": "外冷内热、聪慧通透、有自己求道之心,不依附他人。",
        "motivation": "勘破宗门秘辛、追求自己的道;对沈砚有深沉而克制的情意。",
        "secrets": "其魂魄承载一段远古因果,中后期将生死成为主角最大执念(F002)。",
    })
    print("[OK] 角色: 苏挽笙(情执对象)")

    print(f"\n[DONE] 项目 {pid} 初始化完成: 3 bible + 3 角色")
    print(f"下一步(纯大纲压测):")
    print(f'  POST /api/automation/start {{"projectId":{pid},"startChapterNo":1,"chapterCount":200,"outlineOnly":true}}')
    print(f"PID={pid}")
    return pid


if __name__ == "__main__":
    main()
