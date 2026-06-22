# MCP 文档完成后：后续实现路线

> 版本：v0.1  
> 日期：2026-06-22  
> 适用项目：AI 长篇小说创作系统 / Novel Memory Engine  
> 当前状态：已完成 MCP 文档  
> 下一目标：跑通“AI 通过 MCP 读取上下文 → 写章节 → 生成 Chapter Commit → 更新长期记忆”的最小闭环

---

## 1. 当前阶段判断

你已经完成 **MCP 文档**，说明系统的工具能力、资源能力、Prompt 能力已经有了设计说明。

但现在不建议继续只扩文档，下一步应该进入：

```text
最小可运行闭环开发
```

核心目标：

```text
MCP 读取项目上下文
   ↓
AI 生成章节内容
   ↓
系统保存章节草稿
   ↓
AI 抽取 Chapter Commit
   ↓
用户确认
   ↓
系统更新长期记忆
```

---

## 2. 后续总路线

建议后续按 7 个阶段推进：

```text
1. 数据库与核心后端
2. MCP Server 最小实现
3. 小说长期记忆最小闭环
4. AI Worker
5. 前端 AI 工作台
6. 质量审稿与去 AI 化
7. 集成 OpenClaw / Claude Code / 其他 Agent
```

优先级最高的是：

```text
数据库核心表
+
Spring Boot API
+
MCP Server 最小工具集
+
上下文包生成
+
AI 写章
+
Chapter Commit
+
长期记忆更新
```

---

## 3. 第一阶段：数据库与核心后端

### 3.1 目标

先让系统具备基础数据管理能力。MCP 只是让 AI 能调用系统能力，但真正的数据必须落在后端和数据库里。

### 3.2 核心表

第一版必须先建这些表：

```text
novel_project
novel_bible
novel_chapter
novel_chapter_version
novel_character
novel_character_state
novel_foreshadowing
novel_task
novel_context_pack
novel_context_pack_item
novel_chapter_commit
```

### 3.3 后端 API

Spring Boot 第一版需要实现：

```text
项目 CRUD
小说圣经 CRUD
章节 CRUD
章节版本 CRUD
角色 CRUD
角色状态 CRUD
伏笔 CRUD
任务 CRUD
上下文包生成
Chapter Commit 保存
Chapter Commit 应用
```

### 3.4 第一阶段交付物

```text
1. 数据库可启动
2. 核心表已创建
3. Spring Boot 项目可启动
4. 基础 CRUD 接口可用
5. 能创建小说项目
6. 能写入小说圣经
7. 能创建角色、角色状态、伏笔和任务
```

---

## 4. 第二阶段：MCP Server 最小实现

### 4.1 目标

MCP 第一版不要做太多工具。先让 AI 能完成：

```text
查询上下文
创建任务
生成上下文包
保存草稿
抽取提交
应用提交
```

### 4.2 MCP 工具清单

第一版建议只暴露 8 个工具：

| MCP Tool | 作用 | 是否必须 |
|---|---|---|
| `query_project_state` | 查询项目当前剧情状态 | 必须 |
| `query_character_state` | 查询角色当前状态、已知信息、目标 | 必须 |
| `query_foreshadowing` | 查询伏笔状态 | 必须 |
| `create_writing_task` | 创建写作任务 | 必须 |
| `generate_context_pack` | 生成本次 AI 写作上下文包 | 必须 |
| `save_chapter_draft` | 保存 AI 生成的章节草稿 | 必须 |
| `extract_chapter_commit` | 从章节中抽取结构化状态更新 | 必须 |
| `apply_chapter_commit` | 用户确认后应用长期记忆更新 | 必须 |

### 4.3 MCP Server 目录结构

```text
mcp-server/
├─ tools/
│  ├─ project_tools.py
│  ├─ character_tools.py
│  ├─ foreshadowing_tools.py
│  ├─ task_tools.py
│  ├─ context_pack_tools.py
│  └─ commit_tools.py
├─ resources/
│  ├─ project_resource.py
│  ├─ chapter_resource.py
│  └─ context_pack_resource.py
├─ prompts/
│  ├─ write_chapter.md
│  ├─ review_chapter.md
│  ├─ deai_rewrite.md
│  └─ extract_commit.md
└─ server.py
```

### 4.4 MCP 与后端关系

推荐关系：

```text
AI Agent / OpenClaw / Claude Code
   ↓
MCP Server
   ↓
Spring Boot API
   ↓
PostgreSQL
```

注意：

```text
MCP Server 不直接承载复杂业务逻辑。
MCP Server 只作为 AI 调用系统能力的接口层。
核心业务逻辑仍放在 Spring Boot 后端。
```

---

## 5. 第三阶段：写一章的最小闭环

### 5.1 目标

这是整个系统最重要的开发目标。不是做很多页面，而是跑通：

```text
创建任务
   ↓
生成上下文包
   ↓
AI 写章节
   ↓
保存草稿
   ↓
抽取 Chapter Commit
   ↓
用户确认
   ↓
应用 Commit
   ↓
更新长期记忆
```

### 5.2 标准流程

```text
用户创建写作任务
   ↓
MCP 调用 generate_context_pack
   ↓
AI 获取上下文包
   ↓
AI 生成章节正文
   ↓
MCP 调用 save_chapter_draft
   ↓
AI / Worker 抽取 Chapter Commit
   ↓
用户审核 Commit
   ↓
MCP 调用 apply_chapter_commit
   ↓
系统更新角色、伏笔、任务、摘要
```

### 5.3 成功标准

能演示：

```text
1. 创建一个小说项目
2. 添加小说圣经
3. 添加 2 个角色
4. 添加 1 个伏笔
5. 创建“写第 1 章”任务
6. AI 通过 MCP 查询上下文
7. AI 生成上下文包
8. AI 写出第 1 章
9. 系统保存章节草稿
10. AI 抽取 Chapter Commit
11. 用户确认应用 Commit
12. 系统自动更新角色状态和伏笔状态
13. 自动生成第 2 章任务
```

---

## 6. 第四阶段：Context Pack 上下文包

### 6.1 上下文包作用

上下文包是系统的核心。AI 不是凭记忆写，而是每次写作前，由系统自动准备：

```text
当前任务相关的最小必要上下文
```

### 6.2 上下文包生成顺序

MVP 建议固定顺序：

```text
1. 小说圣经
2. 当前项目状态
3. 本章写作任务
4. 相关角色状态
5. 相关伏笔
6. 最近 3 章摘要
7. 相关历史片段
8. 禁止事项
9. 输出格式要求
```

### 6.3 MVP 简化策略

第一版不需要马上做复杂向量检索。先用：

```text
最近章节摘要
+
手动关联角色
+
手动关联伏笔
+
关键词检索历史章节
```

后面再升级：

```text
pgvector
混合检索
上下文重排
token 预算
相关性评分
```

### 6.4 上下文包模板

```md
# 本次 AI 写作上下文包

## 一、任务说明

- 项目：
- 章节：
- 任务类型：
- 本章目标：

## 二、小说圣经

- 世界观：
- 核心规则：
- 文风规则：
- 禁止事项：

## 三、当前剧情状态

- 当前主线：
- 当前支线：
- 当前时间点：
- 当前地点：

## 四、相关角色状态

### 角色 A

- 当前位置：
- 身体状态：
- 心理状态：
- 已知信息：
- 未知信息：
- 当前目标：
- 语言风格：

## 五、相关伏笔

| 编号 | 标题 | 状态 | 说明 | 本章处理 |
|---|---|---|---|---|

## 六、最近章节摘要

- 第 N-3 章：
- 第 N-2 章：
- 第 N-1 章：

## 七、相关历史片段

列出检索到的关键原文或摘要。

## 八、本章禁止事项

- 不能提前揭示主线秘密。
- 不能改变角色已知信息。
- 不能随意新增重大设定。
- 不能回收未到时机的伏笔。

## 九、输出要求

请输出：

1. 本章章节计划
2. 本章正文
3. Chapter Commit JSON
```

---

## 7. 第五阶段：Chapter Commit

### 7.1 作用

Chapter Commit 是长期记忆系统的入口。AI 写完章节后，不能直接修改长期记忆，必须先生成结构化状态更新提交，用户确认后再应用。

### 7.2 Chapter Commit JSON

```json
{
  "chapterNo": 1,
  "title": "",
  "summary": "",
  "events": [
    {
      "title": "",
      "location": "",
      "eventTime": "",
      "characters": [],
      "description": "",
      "consequence": ""
    }
  ],
  "characterStateUpdates": [
    {
      "characterName": "",
      "currentLocation": "",
      "physicalState": "",
      "mentalState": "",
      "knownInformation": "",
      "unknownInformation": "",
      "relationshipChanges": "",
      "currentGoal": ""
    }
  ],
  "foreshadowingUpdates": [
    {
      "code": "",
      "status": "",
      "note": ""
    }
  ],
  "plotThreadUpdates": [
    {
      "code": "",
      "status": "",
      "progressNote": ""
    }
  ],
  "newTasks": [
    {
      "taskType": "",
      "title": "",
      "description": "",
      "priority": "",
      "dueChapterNo": null
    }
  ],
  "continuityRisks": [
    {
      "type": "",
      "severity": "",
      "description": "",
      "suggestion": ""
    }
  ]
}
```

### 7.3 Commit 状态

建议状态：

```text
pending
reviewed
applied
rejected
failed
```

流程：

```text
AI 抽取 Commit
   ↓
status = pending
   ↓
用户审核
   ↓
确认应用
   ↓
status = applied
   ↓
更新长期记忆
```

### 7.4 Commit 应用范围

应用 Commit 时更新：

```text
novel_chapter.summary
novel_character_state
novel_foreshadowing
novel_task
novel_chapter_commit
```

后续可增加：

```text
novel_event
novel_plot_thread
novel_timeline
novel_reader_expectation
```

---

## 8. 第六阶段：AI Worker

### 8.1 为什么需要 AI Worker

MCP Server 负责给 AI Agent 调用工具。但这些任务不建议全部放在 MCP Server 里：

```text
AI 生成
审稿
抽取 JSON
生成摘要
embedding
去 AI 化
```

这些更适合放在 AI Worker。

### 8.2 Worker 架构

推荐：

```text
Spring Boot 创建任务
   ↓
Redis 队列
   ↓
Python Worker 消费任务
   ↓
调用 LLM
   ↓
解析结果
   ↓
写回 Spring Boot
```

### 8.3 Worker 任务类型

第一版任务类型：

```text
GENERATE_CHAPTER_CONTENT
EXTRACT_CHAPTER_COMMIT
GENERATE_CHAPTER_SUMMARY
QUALITY_REVIEW_CHAPTER
DEAI_REVIEW_CHAPTER
BUILD_EMBEDDING
```

### 8.4 Worker 与 MCP 关系

推荐调用链：

```text
MCP Server
   ↓
Spring Boot API
   ↓
Redis Job
   ↓
Python AI Worker
```

MCP 工具可以触发 Worker，但不直接执行复杂 AI 任务。

---

## 9. 第七阶段：前端 AI 工作台

### 9.1 开发时机

前端不要太早做复杂。建议等下面链路跑通后再重点做前端：

```text
后端基础数据
+
MCP 最小工具
+
上下文包生成
+
AI 写章
+
Chapter Commit
```

### 9.2 前端技术栈

你前面已经确定希望系统更 AI 化，推荐：

```text
Next.js
React
TypeScript
Tailwind CSS
shadcn/ui
Vercel AI SDK
assistant-ui
Tiptap
Monaco Editor
```

### 9.3 MVP 页面

第一版只做 6 个页面：

```text
1. 项目总览
2. 小说圣经
3. 章节管理
4. 角色 / 伏笔管理
5. AI Writing Studio
6. Chapter Commit 审核页
```

### 9.4 AI Writing Studio 三栏布局

```text
┌──────────────┬──────────────────────────┬──────────────────┐
│ 左侧导航      │ 中间创作区                 │ 右侧 AI Copilot   │
│              │                          │                  │
│ 项目          │ 上下文包预览                │ AI 状态           │
│ 章节          │ 章节正文编辑器              │ 审稿建议          │
│ 任务          │ 章节计划                    │ 去 AI 化问题      │
│ 伏笔          │ Chapter Commit              │ 伏笔提醒          │
│ 角色状态      │ 版本对比                    │ 一键局部重写      │
└──────────────┴──────────────────────────┴──────────────────┘
```

---

## 10. 第八阶段：质量审稿与去 AI 化

### 10.1 开发时机

质量审稿和去 AI 化不要放在第一优先级。先保证：

```text
写章
+
Commit
+
长期记忆更新
```

跑通后再加审稿。

### 10.2 第一版质量检查

基础质量检查只检查：

```text
剧情是否推进
人物行为是否合理
是否违反角色状态
是否遗漏伏笔
结尾是否有钩子
```

### 10.3 第一版去 AI 化检查

第一版去 AI 化只检查：

```text
套话
过度解释
对话说明书化
情绪词过多
模板化结尾
```

---

## 11. 推荐开发顺序

严格建议按这个顺序：

```text
第 1 步：建数据库核心表
第 2 步：实现 Spring Boot 基础 API
第 3 步：实现 MCP Server skeleton
第 4 步：实现 8 个 MCP tools
第 5 步：实现 generate_context_pack
第 6 步：实现 AI 写章 Worker
第 7 步：实现 save_chapter_draft
第 8 步：实现 extract_chapter_commit
第 9 步：实现 apply_chapter_commit
第 10 步：用 Claude Code / OpenClaw 通过 MCP 跑通一章
第 11 步：再做 Next.js AI 工作台
第 12 步：再做质量审稿和去 AI 化
```

---

## 12. 里程碑规划

### 里程碑 1：基础数据可用

交付：

```text
项目、小说圣经、章节、角色、伏笔、任务能创建和查询
```

验收：

```text
可以手动创建一个小说项目，并录入基础设定。
```

### 里程碑 2：MCP 工具可用

交付：

```text
8 个 MCP Tools 可调用
```

验收：

```text
Claude Code / OpenClaw 可以通过 MCP 查询项目状态、角色状态和伏笔状态。
```

### 里程碑 3：上下文包可生成

交付：

```text
generate_context_pack 可用
```

验收：

```text
输入“写第 1 章”任务后，系统能生成完整上下文包。
```

### 里程碑 4：AI 能写章并保存

交付：

```text
AI 生成正文并保存 chapter draft
```

验收：

```text
系统生成 novel_chapter_version，正文可查看。
```

### 里程碑 5：Chapter Commit 可应用

交付：

```text
extract_chapter_commit
apply_chapter_commit
```

验收：

```text
用户确认后，角色状态和伏笔状态被更新。
```

### 里程碑 6：前端 AI 工作台

交付：

```text
AI Writing Studio
Chapter Commit 审核页
```

验收：

```text
用户可以在页面里完成写章、查看上下文、审核 Commit。
```

### 里程碑 7：质量和去 AI 化

交付：

```text
质量报告
AI 味检测报告
问题卡片
局部重写入口
```

验收：

```text
系统能识别明显剧情问题和 AI 味问题。
```

---

## 13. 最小演示案例

建议准备一个测试小说项目：

```text
项目名：青州旧剑
题材：玄幻悬疑
目标：测试长期记忆和伏笔追踪
角色：
- 林照夜
- 沈清寒
伏笔：
- F001 黑色断剑
任务：
- 写第 1 章，埋设黑色断剑伏笔
```

演示流程：

```text
1. 创建项目“青州旧剑”
2. 写入小说圣经
3. 创建角色林照夜、沈清寒
4. 创建伏笔 F001 黑色断剑
5. 创建写第 1 章任务
6. 生成上下文包
7. AI 写第 1 章
8. 保存草稿
9. 抽取 Chapter Commit
10. 用户确认应用
11. 系统更新 F001 状态为“已埋设”
12. 系统生成第 2 章任务
```

---

## 14. 风险与处理

| 风险 | 表现 | 处理方式 |
|---|---|---|
| MCP 工具太多 | 第一版开发失控 | 只做 8 个核心工具 |
| AI 输出 JSON 不稳定 | Commit 解析失败 | JSON Schema 校验 + 重试 |
| AI 乱改设定 | 长期记忆被污染 | Commit pending，用户确认后应用 |
| 上下文包太长 | 模型成本高、速度慢 | MVP 先固定规则，后续加 token 预算 |
| Worker 逻辑复杂 | MCP 和 Worker 职责混乱 | MCP 只做工具入口，AI 任务交给 Worker |
| 前端过早复杂 | 开发周期拉长 | 先跑通链路，再做 AI 工作台 |
| 伏笔状态不准 | 后续剧情偏移 | 伏笔必须编号，Commit 更新必须审核 |
| 角色认知混乱 | 人物突然知道不该知道的事 | 角色状态中记录已知信息和未知信息 |

---

## 15. 最终结论

MCP 文档完成后，真正要做的不是继续扩文档，而是进入最小闭环开发。

核心链路是：

```text
MCP 读取上下文
   ↓
AI 写章节
   ↓
生成 Chapter Commit
   ↓
用户确认
   ↓
系统更新长期记忆
```

最优先开发：

```text
数据库核心表
Spring Boot API
MCP Server 最小工具集
generate_context_pack
save_chapter_draft
extract_chapter_commit
apply_chapter_commit
```

只要这个闭环跑通，系统就从“设计文档”进入了“可用产品原型”。
