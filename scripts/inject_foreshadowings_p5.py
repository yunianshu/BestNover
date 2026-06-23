#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Re-inject the 5 foreshadowings with correct Chinese enum statuses."""
import json, urllib.request, urllib.error

BASE = 'http://localhost:8080/api'
PID = '/projects/5'

def post(path, payload):
    body = json.dumps(payload, ensure_ascii=False).encode('utf-8')
    req = urllib.request.Request(BASE + path, data=body,
                                 headers={'Content-Type': 'application/json'}, method='POST')
    try:
        return json.loads(urllib.request.urlopen(req).read().decode('utf-8'))
    except urllib.error.HTTPError as e:
        return {'ERROR': e.code, 'body': e.read().decode('utf-8', errors='replace')[:300]}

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
    print(f"FS {f['code']}: {'OK id=' + str(r.get('id')) if 'id' in r else r}")
print("DONE")
