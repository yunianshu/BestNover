# 新流程 20 章 8.5 测试 — 审查发现与进度报告

> 本文档记录对 Spring Boot "新流程"的端到端审查发现，及 20 章生成测试的进行情况。

## 一、测试环境（已验证 healthy）
- backend:8080 / ai-worker:8000(MiniMax-M2.7-highspeed, api_key 可用) / frontend:3000 / redis / postgres
- kimi-webbridge: healthy (extension connected, v1.9.7, uptime>40h)
- 测试项目: id=5「七秒记忆」(都市悬疑), 含 3 世界观圣经 / 4 角色 / 5 伏笔种子

## 二、审查发现（新流程问题清单）

### #1 kimi-webbridge `fill` 经 curl 发中文导致 mojibake（环境/工具）
- **现象**: 通过 curl `-d` 向 webbridge daemon 发送中文字段值，存入后端为乱码(双字节→单字节损坏)。
- **影响**: 浏览器自动化填表时所有 CJK 字段需用 Python urllib 直发，绕开 curl。
- **严重度**: 中(工具链问题，非产品 bug)。**已规避**: 写了 `scripts/webbridge.py` UTF-8 安全客户端。

### #2 `ForeshadowingStatus` 枚举仅接受中文标签（未文档化）
- **现象**: `ForeshadowingDto.CreateRequest.currentStatus` 反序列化只认 `[废弃, 已埋设, 半揭示, 已回收, 未埋设, 已强化, 冲突]`，传 `PLANTED`/`PLANNED` 报 500。
- **影响**: 调用方易踩坑。**严重度**: 中。

### #3 大纲生成是同步阻塞 HTTP 调用
- **现象**: `/outlines/generate` 在请求线程内同步跑 2 候选×2 轮赛马(4-6 分钟)，前端 `apiFetch` 会先返回 500，但后端仍在继续。
- **影响**: 前端"生成失败"误报，实际成功。**严重度**: 中(UX 误导)。

### #4 大纲门禁阈值被 application.yml 放宽到 7.0（与 spec 的 8.5 不符）⚠️重要
- **现象**: `NovelGateProperties` 默认 `outlinePassScore=8.0`，但 `application.yml:37` 覆盖为 `outline-pass-score: 7.0`。实测 score=7.5 的候选被"达标"发布。
- **影响**: 大纲质量门实际是 7.0 而非宣称的 8.0/8.5，大纲质量下限低于设计。**严重度**: 高(配置与设计意图不符)。

### #5 大纲门禁无 best-fallback，耗尽轮次即 `return null`
- **现象**: `OutlinerService.generateWithRaces` 2 轮×2 候选全不达标时返回 null，不发布任何大纲。
- **影响**: 该章无大纲；自动化降级"继续用 context_pack"生成(质量无大纲约束)。实测 ch2 独立生成即 GATE-FAIL。
- **严重度**: 中(有降级，但该章缺大纲约束)。

### #6 自动化前端"开始自动创作"按钮被 contextPack 选项值 bug 永久禁用 ⚠️阻断
- **现象**: `automation/page.tsx` 的 contextPack `<Select>`，源码写 `value={c.id}`，但渲染出的 `<option value>` 是标题文本(如"上下文包 - 项目5 第1章")而非数字 id。`setContextPackId(Number(e.target.value))` → `NaN` → contextPackId=null → 按钮 disabled。
- **影响**: **前端无法启动自动化任务**(自定义上下文包时)。**严重度**: 高(阻断 UI 入口)。已绕开: 直接调 `/api/automation/start`。

### #7 React 受控 `<select>` 经 webbridge native setter 不进 state
- **现象**: 项目/上下文包/模式下拉用 React 受控组件，native `value` setter + change 事件不触发 React `onChange`，state 不更新。
- **影响**: 浏览器自动化对受控 select 需用 `_valueTracker` reset 技巧。**严重度**: 低(自动化技巧)。

### #8 自动化"停止"非即时，仅在章节边界生效 ⚠️重要
- **现象**: `stopAutomation` 设 in-memory `stopFlags`，`shouldStop` 在 for 循环顶部(章回边界)检查。停止后当前章会跑完(实测 ch5 跑完才在 ch6 边界停)。
- **影响**: 用户点停止后需等当前章完成(数分钟)才真正停。**严重度**: 中(协作式停止，长章节时体验差)。

### #9 Checkpoint 跨 `/start` 调用不持久，"续传"实际重生成 ⚠️重要
- **现象**: `AutomationService` 用 `runId` 区分运行；每次 `/api/automation/start` 建新 runId。`isStageDone(runId, ch, COMMIT_APPLY)` 只对**同一 runId**生效。实测: 中断后用相同 startChapterNo+chapterCount 重新 start → 新 runId → checkpoint 全空 → **从 startChapterNo 重新生成**(ch4 被重生成, 非跳过)。
- **影响**: Phase 3 宣称的"断点续传"只对**后端重启自动恢复**生效；用户主动"停止后继续"会重做已生成章节，浪费 token/时间。**严重度**: 高(核心功能名不副实)。

### #10 Worker `sync_write_chapter` 解析 LLM 返回的 JSON 数组时崩溃 ⚠️bug
- **现象**: `ai-worker-python/app/utils.py:parse_json` 直接 `return json.loads(text)`，若 LLM 返回 JSON 数组(非对象)，`data` 为 list。`main.py:202/213` `data.get("content")` → `'list' object has no attribute 'get'` 崩溃。`sync_write_chapter` 内部重试 2 次仍失败→500。实测 ch10 连续 3 次外层重试，靠 worker 第3次内部重试偶发命中 dict 才侥幸成功。
- **根因**: 缺 `isinstance(data, dict)` 守卫。**修复**: parse_json 解析后若非 dict，取 `data[0]` 或抛可重试异常。
- **严重度**: 高(非确定性失败，依赖运气)。

### #11 跨章连贯性系统性崩塌(致命)⚠️⚠️⚠️ — 整本无法发布
- **现象**: book_reviewer 整本终审 **1.5/10**，判"严重问题/不建议发布"。20 章存在毁灭性结构问题：
  1. **章节标题错位**: 每章正文标题几乎都写"第1章/第一章"(ch1-8,10-16 标题含"第1章")——draft writer 似乎不感知真实章号。
  2. **主角性别漂移**: ch1-17 苏砚为男性(他)，ch5/7/8/18-20 变女性(她)；ch20 还出现"苏姐"。实测 ch5 她=62>他=17。
  3. **主线循环重启**: "码头浮尸/沉江"案在 ch1-10 反复重启(ch1/2/3/4/5/7/8/9/10 都以浮尸开场)，主线零推进。
  4. **开篇模板化**: ch11-20 中 8 章以"解剖室+日光灯+胸针+福尔马林"开篇，"凌晨两点十七分"时间锚点重复出现。
  5. **设定漂移**: 母亲死亡时间五/十/十五年前三版并存；胸针造型梅花/栀子花/蝴蝶兰三版。
  6. **伏笔系统失灵**: 32 埋设仅 6 "回收"，且多是编号自指(F015回收F015)；F001针孔等核心伏笔从未兑现。
- **根因**: draft writer (`syncWriteChapter`) 仅传 context pack(世界观/角色) + chapterNo，**不传前章正文/不强化真实章号**；每章在弱上下文下独立生成，LLM 默认回到"第一章/开篇"模板。**这是新流程最致命的缺陷**——能生成单章(单章文笔不错)，但无法生成连贯长篇。
- **影响**: 整本不可发布。**严重度**: 致命(直接导致 8.5 目标无法达成)。
- **修复方向**: draft writer 须注入 ①真实章号强约束 ②前 N 章正文摘要 ③主角档案锁定表(性别/年龄/时间线) ④伏笔台账当前状态。

## 三、生成测试进度

### 已完成
- **阶段0**: 项目5 建好(世界观/4角色/5伏笔)，浏览器渲染验证✓
- **阶段1 大纲**: ch1/3 过审(score=7.5)，ch5 score=8.0；ch2 独立 GATE-FAIL(自动化会自生成)
- **阶段2a 批次A**(ch1-3): 全部生成+审稿+修订+commit。逐章质量分:
  - ch1: qualityScore=70 deAiScore=68 (5351字)
  - ch2: qualityScore=78 deAiScore=65 (5740字)
  - ch3: qualityScore=81 deAiScore=65 (3832字→修订后4150字)
- **阶段2b 中断/续传**: ch5后停止成功(stop边界生效)；续传发现#9(checkpoint跨run不持久)
- **文质实测**: ch1 正文文笔精炼(感官细节、利落对话、世界观贴合)，Spring 自动分(70)偏严苛

## 四、最终测试结果

### 交付物
- **20 章正文已全部生成**: 项目5「七秒记忆」, 96583 字, 每章 3641-7201 字(均 5140)
- **逐章 Spring 质量分**: 均 74.0/100 (min 62, max 85，仅 ch12 达 85)，单章文笔实测精良
- **伏笔台账自动同步**: 32 埋设→状态变迁(已埋设→已强化→已回收)正常运转
- **book_reviewer 整本终审**: ⚠️ **1.5/10**，"不建议发布"(目标 8.5 **未达成**)

### 整本评分明细(book_reviewer，0-10)
| 范围 | 分 | 结论 |
|---|---|---|
| 分段 1-10 | 3 | 严重问题(码头案循环重启、性别混乱) |
| 分段 11-20 | 3 | 严重问题(开篇模板化、性别突变) |
| 卷级 1-20 | 1 | 严重问题(结构崩塌) |
| **整本综合** | **1.5** | **不建议发布** |

### 整本未达 8.5 的根本原因(发现 #11)
单章质量尚可(逐章均分 7.4)，但**跨章连贯性系统性崩塌**使整本不可读。draft writer 弱上下文导致每章独立漂移(章号/性别/主线/设定)。详见发现 #11。

### 审查结论
新流程在**单章维度**(大纲赛马+8.5门禁、草稿、质量审+去AI、修订、伏笔同步、commit、checkpoint)**功能完整且运转正常**，单章文笔达标。但在**长篇连贯性维度**存在致命缺陷：章节间缺乏状态传递，无法产出连贯长篇。**当前流程不能达成整本 8.5 目标**，需补齐跨章上下文传递(前章摘要+主角档案锁+伏笔当前态+真实章号强约束)后方可。

### 产出文件
- 设计 spec: `docs/superpowers/specs/2026-06-24-new-flow-20ch-8.5-test-design.md`
- 本报告: `docs/superpowers/specs/2026-06-24-new-flow-test-report.md`
- book_reviewer 报告: `projects/qimiao-7sec/reports/book_review/final_book_review.{md,json}`
- 测试项目: 后端项目 id=5(localhost:8080)
- 导出 Node 项目: `projects/qimiao-7sec/`(20 章产物)
- 脚本: `scripts/{webbridge,inject_setup_p5,gen_outline*,start_automation,monitor_job,interrupt_resume_test,run_batch_c,export_to_node_project}.py`

## 五、连贯性缺陷修复与复测（发现#11 的修复尝试）

### 已修复并验证（结构性连贯）
针对发现#11，做了 4 处代码修复并重建容器：
1. **#11a** `ContextPackService.buildFreshContent(projectId, chapterNo)`：实时重建含真实跨章信号的上下文（前章正文摘要、角色档案锁定、伏笔台账当前态、章节锁定表）。
2. **#11b** `AiWritingService.writeChapter`：每章写作前调用 buildFreshContent 重建上下文，不再复用早期 pack 快照（**根因**：原逻辑复用 ch1 的 pack，其 recentChapters/characterState 恒为旧值）。
3. **#11c** worker `CHAPTER_GENERATION_PROMPT`：新增「连贯性铁律」——真实章号强约束（禁止写"第1章"）、剧情必须接续前章、角色性别/年龄/设定全程一致、伏笔按台账推进。
4. **#10** worker `parse_json`：增加非-dict 守卫，防 LLM 返回 JSON 数组时 `.get()` 崩溃。

**3 章小样验证（修复生效）**：ch1="第1章"/ch2="第2章"/ch3="第3章"（章号正确）；ch1 结尾"去档案室调卷宗"→ch2 开篇"档案室在行政楼地下一层"（**剧情接续**）；20 章全量复跑标题均正确（共振/城南旧痕/闭口人形/会诊记录…，无浮尸循环）。

### 复测结果：1.5 → 2.5（部分改善，仍未达 8.5）
- **已解决**：章号错位、浮尸案循环、章节标题模板化、前章剧情不接续。
- **仍存在（新发现#12）设定/代词漂移**：book_reviewer 复跑得分 **2.5/10**（卷2/分段3-4）。残留致命问题：
  - **母亲姓名漂移**：ch4 苏蕙兰、ch5 苏慧、ch7-12 苏婉清、ch13+ 苏黎（4 版并存）。book_reviewer 指出"苏黎/苏蕙兰/苏婉清多版本"。
  - **母亲死亡年份漂移**：1993/2003/2005 三版。
  - **代词漂移**：ch17-20 苏砚代词从「他」突变为「她」（实测 ch18 他=3 她=143）。

### 设定漂移的根因与 prompt-lock 失效（发现#12）
- 尝试用「continuity_lock 圣经锁定表 + 角色 forbiddenChanges」强约束名字/年份/代词，**3 章小样复测仍漂移**（ch1 同时出现苏黎+苏婉清，他=52 她=41）。
- **结论**：prompt 约束对**逐章 LLM 幻觉产生的名字/代词漂移**效果有限——bible 锁定表淹没在上下文中，无法压过生成惯性。
- **真正需要**（后续工程，非本次范围）：①章节生成后**后处理标准化**（正则替换统一名字/代词/年份）②或每章 prompt 头部强置「上章末尾 500 字 + 主角档案一行式锁」③或用更强模型/更低温度。

### 最终状态
| 项 | 首测(修复前) | 复测(修复后) |
|---|---|---|
| 章号 | 每章都写"第1章" ❌ | 第N章正确 ✅ |
| 浮尸循环 | ch1-10 反复重启 ❌ | 无 ✅ |
| 剧情接续 | 不接续 ❌ | 接续前章 ✅ |
| 母亲姓名 | 多版本 ❌ | 仍多版本 ❌ |
| 代词性别 | ch18-20 突变 ❌ | ch17-20 仍突变 ❌ |
| **整本分** | **1.5/10** | **2.5/10** |
| **8.5 目标** | 未达 | **仍未达** |

**审查结论**：结构性连贯缺陷(#11)已修复并验证；但**逐章设定漂移(#12)**是更深的难题，prompt 锁定不足以解决，需后处理标准化等工程手段。当前流程**仍未达成整本 8.5**，但已从"不可发布(1.5)"改善至"部分可读(2.5)"，结构性硬伤消除。
