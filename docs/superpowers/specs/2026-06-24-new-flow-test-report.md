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

### 进行中 / 待办
- **批次B resume**(ch4-10): 后台运行中
- **批次C**(ch11-20): driver 已启动，B完成后自动接力
- **阶段4 整本终审**: 导出脚本 `scripts/export_to_node_project.py` 已就绪并验证(ch1-5导出OK)；全 20 章到齐后跑 `book_reviewer.py`
