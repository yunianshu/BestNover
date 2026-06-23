#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Inject world bible, 4 characters, 5 foreshadowings into project 5 (七秒记忆)."""
import json, urllib.request, urllib.error, sys

BASE = 'http://localhost:8080/api'
PID = '/projects/5'

def post(path, payload):
    body = json.dumps(payload, ensure_ascii=False).encode('utf-8')
    req = urllib.request.Request(BASE + path, data=body,
                                 headers={'Content-Type': 'application/json'}, method='POST')
    try:
        r = urllib.request.urlopen(req)
        return json.loads(r.read().decode('utf-8'))
    except urllib.error.HTTPError as e:
        return {'ERROR': e.code, 'body': e.read().decode('utf-8', errors='replace')[:400]}
    except Exception as e:
        return {'ERROR': str(e)}

def ok(r):
    return 'OK id=' + str(r.get('id')) if 'id' in r else r

# 1) 世界观圣经
bibles = [
    ('world_setting', '世界观·澜城与七秒记忆',
     '近未来中国沿海城市「澜城」，科技略超前于当下。核心设定：人脑死亡后约7秒内，残留的神经电信号会以碎片化记忆形式短暂留存。极少数特殊体质者（称「读取者」）能在接触死者颅部时读取这7秒。该能力被民间视为都市传说，实际被地下组织「静默者」掩盖与利用。城市灰蓝冷色调，多雨，江岸港口与旧城区并存。', 1),
    ('power_system', '能力设定·七秒读取',
     '苏砚的能力：触碰死者头部，可读取其脑死亡后7秒内的残响记忆——以碎片画面、声音、情绪呈现。限制：①每日最多3次，过量则剧烈头痛、鼻血、短暂失明；②只能读「死」过的脑，对活人无效；③记忆碎片非线性、需推理重组；④死者死前被药物抑制神经则读取空白。能力来源成谜，与苏砚幼年失忆相关。', 2),
    ('core_setting', '核心矛盾与主线',
     '20章内三大案件递进：第1-7章「码头浮尸案」入门；第8-14章「旧城区连环失踪案」深入；第15-20章「静默者总部对决」收束。主线暗线：苏砚母亲十年前的离奇死亡、苏砚自身被植入记忆的秘密。最终指向静默者组织掩盖「记忆读取与植入」技术的阴谋。', 3),
]
for st, title, content, pri in bibles:
    r = post(PID + '/bible', {'sectionType': st, 'title': title, 'content': content,
                              'priority': pri, 'isLocked': True})
    print(f"BIBLE {st}: {ok(r)}")

# 2) 4 角色
chars = [
    {'name': '苏砚', 'alias': '苏法医', 'roleType': 'protagonist',
     'description': '32岁，澜城市公安局首席法医，清瘦、常年黑眼圈、左耳后有烧伤疤。「七秒」能力者。',
     'personality': '冷静克制、理性至上、外冷内热，对死者有近乎执拗的尊重。',
     'motivation': '追查母亲十年前离奇死亡的真相，并为无声的死者代言。',
     'secrets': '幼年曾失忆，自身记忆可能被人为植入；其能力与母亲遗物「银质胸针」有关。',
     'speechStyle': '简短、精准、常带医学或解剖学专业术语，少用感叹。',
     'dialogueStyle': '陈述句为主，偶有冷幽默，紧张时语速反而变慢。',
     'forbiddenChanges': '不能沦为纯超能爽文式主角；不能丢失对死者的共情；不能主动滥用能力谋私利。'},
    {'name': '陆鸢', 'alias': '陆队', 'roleType': 'deuteragonist',
     'description': '29岁，刑侦支队副队长，短发干练，左撇子，枪法精准。奉命监视并调查苏砚。',
     'personality': '多疑、敏锐、重程序正义，但对苏砚渐生信任。',
     'motivation': '查清苏砚能力的来源，破获悬案，立功晋升。',
     'secrets': '其师父曾因调查静默者离奇殉职，她隐瞒了这段渊源。',
     'speechStyle': '直接、带刺、反问多，审讯腔浓。',
     'dialogueStyle': '短句连发，善用沉默施压。',
     'forbiddenChanges': '不能无脑黑化或无脑倒向苏砚；不能失去警察的程序意识。'},
    {'name': '贺知行', 'alias': '贺检', 'roleType': 'supporting_antagonist',
     'description': '45岁，资深检察官，温文尔雅，戴金丝眼镜，手边常备一本旧案卷宗。亦敌亦友。',
     'personality': '城府极深、亦正亦邪，言辞温和却暗藏锋芒。',
     'motivation': '以「维护秩序」之名掌控记忆技术的秘密，立场暧昧。',
     'secrets': '十年前曾签署苏砚母亲案件的封存令，与静默者有千丝万缕联系。',
     'speechStyle': '文雅、引经据典、善用法律术语，从不正面回答。',
     'dialogueStyle': '长句反问，常用「可是」「不过」转折。',
     'forbiddenChanges': '不能彻底洗白成纯好人；不能过早暴露与静默者的关系。'},
    {'name': '「静默者」', 'alias': 'Silencer', 'roleType': 'antagonist',
     'description': '隐藏于澜城地下的神秘组织，成员多以代号相称，核心目标是掩盖并垄断「记忆读取与植入」技术。',
     'personality': '冷酷、组织严密、信奉「遗忘即秩序」。',
     'motivation': '封锁一切关于七秒记忆的真相，消除知情者。',
     'secrets': '掌握记忆植入技术，苏砚的能力或许正是其早期实验的产物。',
     'speechStyle': '统一使用简短、无情感的指令式语言。',
     'dialogueStyle': '代号为名，不留个人语气特征。',
     'forbiddenChanges': '不能在第15章前被正面击溃；不能沦为脸谱化反派，需有理念层面的合理性。'},
]
for c in chars:
    r = post(PID + '/characters', c)
    print(f"CHAR {c['name']}: {ok(r)}")

# 3) 5 伏笔种子
fs_seed = [
    {'code': 'FS-001', 'title': '母亲的银质胸针', 'type': 'item',
     'plantedChapterNo': 1, 'expectedPayoffChapterNo': 12, 'currentStatus': '已埋设',
     'payoffMethod': '揭晓胸针内置微型记忆存储器，存有母亲临终证据',
     'relatedCharacters': '苏砚', 'relatedItems': '银质胸针', 'riskLevel': 'high',
     'notes': '第1章苏砚在解剖时习惯性握住胸针。中段(第6章)显示胸针温热、疑似金属共振。第12章兑现：实为记忆存储器。'},
    {'code': 'FS-002', 'title': '苏砚幼年失忆', 'type': 'secret',
     'plantedChapterNo': 2, 'expectedPayoffChapterNo': 18, 'currentStatus': '已埋设',
     'payoffMethod': '揭晓苏砚自身记忆被人为植入',
     'relatedCharacters': '苏砚', 'relatedItems': '', 'riskLevel': 'high',
     'notes': '第2章提及7岁前记忆完全空白，母亲从不解释。第18章大反转：他的「童年」是植入的。'},
    {'code': 'FS-003', 'title': '七秒能力首次失控', 'type': 'plot',
     'plantedChapterNo': 3, 'expectedPayoffChapterNo': 9, 'currentStatus': '已埋设',
     'payoffMethod': '第9章能力失控，读取到不该存在的「第8秒」记忆',
     'relatedCharacters': '苏砚', 'relatedItems': '', 'riskLevel': 'medium',
     'notes': '第3章连续读取导致鼻血、短暂失明，埋下失控伏笔。第9章强化升级。'},
    {'code': 'FS-004', 'title': '静默者符号', 'type': 'symbol',
     'plantedChapterNo': 5, 'expectedPayoffChapterNo': 15, 'currentStatus': '未埋设',
     'payoffMethod': '符号锁定静默者据点',
     'relatedCharacters': '静默者', 'relatedItems': '静默者徽记', 'riskLevel': 'medium',
     'notes': '第5章死者颈部纹有「闭口人形」符号。第15章确认是静默者标记。'},
    {'code': 'FS-005', 'title': '贺知行的旧案卷宗', 'type': 'clue',
     'plantedChapterNo': 7, 'expectedPayoffChapterNo': 20, 'currentStatus': '未埋设',
     'payoffMethod': '卷宗揭开十年封存令，串联母亲之死与静默者',
     'relatedCharacters': '贺知行', 'relatedItems': '旧案卷宗', 'riskLevel': 'high',
     'notes': '第7章贺知行桌上露出半截卷宗。第20章终章兑现，引爆终极真相。'},
]
for f in fs_seed:
    r = post(PID + '/foreshadowings', f)
    print(f"FS {f['code']}: {ok(r)}")

print("DONE")
