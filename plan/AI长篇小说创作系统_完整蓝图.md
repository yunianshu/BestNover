# AI 长篇小说创作系统完整蓝图

> 版本：v0.1  
> 日期：2026-06-21  
> 定位：1000 万字级 AI 长篇小说创作中台  
> 目标：长期记忆、剧情连续性、伏笔追踪、质量审稿、去 AI 化、版本管理、任务闭环

---

## 1. 系统定位

本系统不是普通的“AI 写小说工具”，而是一个面向长篇创作的 **AI 小说创作中台**。

核心目标：

- 支撑 1000 万字级别长篇小说项目。
- 保证 AI 不忘设定、人设、伏笔、任务和剧情状态。
- 每次生成前自动装配正确上下文。
- 每章生成后自动沉淀角色状态、事件、伏笔、摘要和任务。
- 通过质量审稿系统提高剧情、人物、节奏、钩子、爽点和语言质量。
- 通过去 AI 化系统降低模板感、套话感、解释感和对话同质化。
- 支持章节版本管理、审稿、修改、定稿和长期维护。

一句话总结：

> 系统负责记忆、检索、管理、审稿和沉淀；AI 负责生成、分析、修改和辅助判断。

---

## 2. 核心原则

### 2.1 AI 不记全文，系统记全文

1000 万字不能依赖模型上下文，也不能依赖普通 memory。

正确方式：

```text
原文完整保存
摘要分级压缩
剧情状态结构化
相关内容动态检索
本次任务上下文包化
写完后状态回写
```

### 2.2 写作必须闭环

每一章都必须走完整闭环：

```text
任务创建
  ↓
上下文包生成
  ↓
章节设计
  ↓
正文生成
  ↓
质量审稿
  ↓
去 AI 化
  ↓
事实一致性检查
  ↓
定稿
  ↓
Chapter Commit
  ↓
长期记忆更新
```

### 2.3 状态必须结构化

不能只靠摘要或向量库判断剧情事实。

必须结构化管理：

- 角色现在在哪里。
- 角色知道什么。
- 角色不知道什么。
- 伏笔是否已埋设、强化、半揭示、回收。
- 主线 / 支线当前进度。
- 时间线是否合理。
- 任务是否完成。
- 重大设定是否被修改。

### 2.4 生成前先设计，生成后再审稿

高质量小说不能直接让 AI 写正文。

正确流程：

```text
章节目标
  ↓
章节设计卡
  ↓
场景卡
  ↓
章节计划
  ↓
初稿
  ↓
多维审稿
  ↓
修改任务
  ↓
重写 / 润色
  ↓
定稿
```

---

## 3. 总体架构

### 3.1 最终架构

```text
前端管理后台
   ↓
Spring Boot 后端
   ↓
PostgreSQL 主数据库
   ↓
pgvector 向量检索
   ↓
OpenSearch / Elasticsearch 全文检索
   ↓
Redis 任务队列 / 缓存
   ↓
MinIO / 本地文件存储
   ↓
Python AI Worker
   ↓
LLM Provider：GPT / Claude / Kimi / Qwen / DeepSeek 等
   ↓
OpenClaw / Claude Code / 自定义 Agent
```

### 3.2 MVP 架构

第一版建议简化为：

```text
Vue / React 前端
   ↓
Spring Boot API
   ↓
PostgreSQL + pgvector
   ↓
Redis
   ↓
Python AI Worker
   ↓
单一 LLM Provider
```

---

## 4. 系统模块总览

| 模块 | 说明 | MVP 必须 |
|---|---|---|
| 项目管理 | 管理小说项目、题材、目标字数、状态 | 是 |
| 小说圣经 | 管理世界观、角色核心、规则、禁忌 | 是 |
| 章节管理 | 管理章节正文、章节状态、章节摘要 | 是 |
| 章节版本 | 管理初稿、修改版、去 AI 化版、定稿 | 是 |
| 场景管理 | 拆分章节为场景，管理场景摘要和事件 | 第二阶段 |
| 角色管理 | 管理角色档案、动机、秘密、语言风格 | 是 |
| 角色状态 | 管理角色当前位置、状态、目标、认知 | 是 |
| 人物关系 | 管理角色关系变化日志 | 第二阶段 |
| 剧情线 | 管理主线、支线、人物线、感情线 | 是 |
| 时间线 | 管理事件发生时间和顺序 | 第二阶段 |
| 伏笔管理 | 管理伏笔编号、状态、回收计划 | 是 |
| 读者期待 | 管理读者期待、爽点、悬念回收 | 第二阶段 |
| 任务中心 | 管理写作、修改、伏笔、审稿任务 | 是 |
| 上下文引擎 | 自动装配 AI 本次任务上下文 | 是 |
| AI 写作 | 章节设计、场景卡、正文生成 | 是 |
| Chapter Commit | 写完后结构化沉淀剧情状态 | 是 |
| 质量审稿 | 检查剧情、人物、节奏、钩子、逻辑 | 是 |
| 去 AI 化 | 检查套话、解释感、模板感、对话同质化 | 是 |
| 检索中心 | 全文检索、向量检索、混合检索 | 是 |
| 多模型调度 | 针对不同任务选择不同模型 | 后期 |
| 权限协作 | 多用户、多项目、角色权限 | 后期 |

---

## 5. 七大子系统

### 5.1 小说长期记忆系统

职责：

- 保存完整原文。
- 保存分级摘要。
- 保存结构化设定。
- 保存角色、伏笔、事件、任务状态。
- 支撑跨百万字、千万字的长期引用。

核心数据：

```text
novel_project
novel_bible
novel_chapter
novel_scene
novel_summary
novel_embedding
```

---

### 5.2 剧情状态管理系统

职责：

- 管理当前剧情走到哪里。
- 管理事件、时间线、剧情线。
- 管理角色认知、人物关系、角色状态。
- 管理伏笔和读者期待。

核心数据：

```text
novel_character
novel_character_state
novel_character_knowledge
novel_relationship_log
novel_plot_thread
novel_event
novel_timeline
novel_foreshadowing
novel_reader_expectation
```

---

### 5.3 AI 上下文装配系统

职责：

每次 AI 工作前，自动生成上下文包。

上下文包包含：

```text
小说圣经
当前剧情状态
本章任务
相关角色状态
相关伏笔
相关剧情线
最近章节摘要
相关历史原文
相关样章
禁止事项
输出格式
```

核心数据：

```text
novel_context_pack
novel_context_pack_item
```

---

### 5.4 AI 写作生产系统

职责：

- 生成章节设计卡。
- 生成场景卡。
- 生成章节计划。
- 生成正文初稿。
- 提取 Chapter Commit。
- 生成下一章任务。

流程：

```text
上下文包
  ↓
章节设计卡
  ↓
场景卡
  ↓
正文初稿
  ↓
Chapter Commit
```

---

### 5.5 质量审稿系统

职责：

检查小说是否好看，而不只是是否连贯。

检查维度：

- 剧情推进。
- 人物动机。
- 节奏。
- 冲突。
- 爽点。
- 钩子。
- 伏笔。
- 连续性。
- 语言质感。
- 重复桥段。

核心数据：

```text
novel_quality_rule
novel_quality_review
novel_quality_issue
novel_contradiction
```

---

### 5.6 去 AI 化系统

职责：

降低文本模板感、套话感、解释感、同质化。

检测内容：

- 套话。
- 模板句。
- 过度解释。
- 情绪过满。
- 对话说明书化。
- 句式重复。
- 角色语言同质化。
- 结尾公式化。

核心数据：

```text
novel_author_style_profile
novel_style_sample
novel_ai_flavor_rule
novel_forbidden_phrase
novel_ai_flavor_review
novel_ai_flavor_issue
novel_deai_task
```

---

### 5.7 版本 / 任务 / 发布管理系统

职责：

- 章节版本管理。
- 修改任务管理。
- 审核状态管理。
- 定稿管理。
- 后续导出、发布、备份。

核心数据：

```text
novel_chapter_version
novel_task
```

---

## 6. 完整写作流程

### 6.1 标准流程

```text
1. 创建本章写作任务
2. 系统生成上下文包
3. AI 生成章节设计卡
4. 系统检查章节设计卡
5. AI 生成场景卡
6. 系统检查场景卡
7. AI 生成章节初稿
8. 系统做连续性检查
9. 系统做质量审稿
10. 系统做去 AI 化检测
11. 系统生成修改任务
12. AI 局部修改
13. 系统做事实一致性检查
14. 用户确认定稿
15. AI 生成 Chapter Commit
16. 用户确认 Chapter Commit
17. 系统更新长期记忆
18. 系统生成下一章任务
```

### 6.2 MVP 简化流程

```text
1. 创建写作任务
2. 生成上下文包
3. 生成章节计划
4. 生成正文初稿
5. 基础质量检查
6. 基础去 AI 化检查
7. 生成 Chapter Commit
8. 用户确认应用
9. 更新角色、伏笔、任务、摘要
```

---

## 7. 数据库总览

### 7.1 项目与设定

```text
novel_project
novel_bible
novel_author_style_profile
novel_style_sample
```

### 7.2 正文与摘要

```text
novel_chapter
novel_scene
novel_chapter_version
novel_summary
```

### 7.3 角色与关系

```text
novel_character
novel_character_state
novel_character_knowledge
novel_relationship_log
```

### 7.4 剧情与时间线

```text
novel_plot_thread
novel_event
novel_timeline
```

### 7.5 伏笔与期待

```text
novel_foreshadowing
novel_reader_expectation
```

### 7.6 任务与提交

```text
novel_task
novel_chapter_commit
```

### 7.7 检索

```text
novel_embedding
```

### 7.8 质量

```text
novel_quality_rule
novel_quality_review
novel_quality_issue
novel_contradiction
```

### 7.9 去 AI 化

```text
novel_ai_flavor_rule
novel_forbidden_phrase
novel_ai_flavor_review
novel_ai_flavor_issue
novel_deai_task
```

### 7.10 上下文

```text
novel_context_pack
novel_context_pack_item
```

---

## 8. 核心表设计摘要

### 8.1 novel_project

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| name | VARCHAR | 项目名称 |
| genre | VARCHAR | 题材 |
| style | TEXT | 风格 |
| target_words | BIGINT | 目标字数 |
| current_words | BIGINT | 当前字数 |
| status | VARCHAR | 状态 |
| created_at | TIMESTAMP | 创建时间 |
| updated_at | TIMESTAMP | 更新时间 |

### 8.2 novel_bible

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| section_type | VARCHAR | 设定类型 |
| title | VARCHAR | 标题 |
| content | TEXT | 内容 |
| priority | INT | 优先级 |
| is_locked | BOOLEAN | 是否锁定 |
| created_at | TIMESTAMP | 创建时间 |
| updated_at | TIMESTAMP | 更新时间 |

section_type 示例：

```text
core_setting
world_rule
cultivation_system
style_rule
forbidden_rule
theme
```

### 8.3 novel_chapter

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| volume_no | INT | 卷号 |
| chapter_no | INT | 章节号 |
| title | VARCHAR | 标题 |
| content | TEXT | 正文 |
| word_count | INT | 字数 |
| summary | TEXT | 摘要 |
| status | VARCHAR | 状态 |

### 8.4 novel_chapter_version

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| chapter_id | BIGINT | 章节 ID |
| version_no | INT | 版本号 |
| version_type | VARCHAR | 版本类型 |
| content | TEXT | 内容 |
| change_summary | TEXT | 修改说明 |
| quality_score | INT | 质量评分 |
| status | VARCHAR | 状态 |

version_type：

```text
outline
draft
reviewed
revised
deai
polished
final
```

### 8.5 novel_character_state

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| character_id | BIGINT | 角色 ID |
| chapter_no | INT | 对应章节 |
| current_location | VARCHAR | 当前位置 |
| physical_state | TEXT | 身体状态 |
| mental_state | TEXT | 心理状态 |
| known_information | TEXT | 已知信息 |
| unknown_information | TEXT | 未知信息 |
| relationship_state | TEXT | 关系状态 |
| current_goal | TEXT | 当前目标 |
| status_note | TEXT | 状态备注 |

### 8.6 novel_foreshadowing

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| code | VARCHAR | 伏笔编号 |
| title | VARCHAR | 标题 |
| type | VARCHAR | 类型 |
| planted_chapter_no | INT | 埋设章节 |
| current_status | VARCHAR | 当前状态 |
| expected_payoff_chapter_no | INT | 预计回收章节 |
| actual_payoff_chapter_no | INT | 实际回收章节 |
| payoff_method | TEXT | 回收方式 |
| related_characters | TEXT | 关联角色 |
| related_items | TEXT | 关联物品 |
| risk_level | VARCHAR | 风险等级 |
| notes | TEXT | 备注 |

状态：

```text
未埋设
已埋设
已强化
半揭示
已回收
废弃
冲突
```

### 8.7 novel_task

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| task_type | VARCHAR | 任务类型 |
| title | VARCHAR | 标题 |
| description | TEXT | 描述 |
| priority | VARCHAR | 优先级 |
| status | VARCHAR | 状态 |
| related_chapter_no | INT | 关联章节 |
| related_character_ids | TEXT | 关联角色 |
| related_foreshadowing_ids | TEXT | 关联伏笔 |
| due_chapter_no | INT | 截止章节 |
| result | TEXT | 结果 |

task_type：

```text
write_chapter
revise_chapter
payoff_foreshadowing
strengthen_foreshadowing
fix_contradiction
deai_rewrite
quality_revision
```

### 8.8 novel_context_pack

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| task_id | BIGINT | 任务 ID |
| chapter_no | INT | 章节号 |
| title | VARCHAR | 标题 |
| content | TEXT | 上下文包正文 |
| token_estimate | INT | 预估 token |
| status | VARCHAR | 状态 |
| created_at | TIMESTAMP | 创建时间 |

### 8.9 novel_context_pack_item

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| context_pack_id | BIGINT | 上下文包 ID |
| item_type | VARCHAR | 内容类型 |
| source_type | VARCHAR | 来源类型 |
| source_id | BIGINT | 来源 ID |
| title | VARCHAR | 标题 |
| content | TEXT | 内容 |
| priority | INT | 优先级 |
| token_estimate | INT | 预估 token |

### 8.10 novel_chapter_commit

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGSERIAL | 主键 |
| project_id | BIGINT | 项目 ID |
| chapter_id | BIGINT | 章节 ID |
| version_id | BIGINT | 版本 ID |
| commit_json | JSONB | 结构化提交内容 |
| status | VARCHAR | 状态 |
| created_at | TIMESTAMP | 创建时间 |
| applied_at | TIMESTAMP | 应用时间 |

---

## 9. API 分组

### 9.1 项目

```http
POST /api/projects
GET  /api/projects
GET  /api/projects/{id}
PUT  /api/projects/{id}
```

### 9.2 小说圣经

```http
POST /api/projects/{projectId}/bible
GET  /api/projects/{projectId}/bible
PUT  /api/bible/{id}
POST /api/bible/{id}/lock
```

### 9.3 章节

```http
POST /api/projects/{projectId}/chapters
GET  /api/projects/{projectId}/chapters
GET  /api/chapters/{id}
PUT  /api/chapters/{id}
POST /api/chapters/{id}/split-scenes
POST /api/chapters/{id}/summarize
```

### 9.4 角色

```http
POST /api/projects/{projectId}/characters
GET  /api/projects/{projectId}/characters
GET  /api/characters/{id}
PUT  /api/characters/{id}
POST /api/characters/{id}/states
GET  /api/characters/{id}/states
```

### 9.5 剧情线

```http
POST /api/projects/{projectId}/plot-threads
GET  /api/projects/{projectId}/plot-threads
PUT  /api/plot-threads/{id}
```

### 9.6 伏笔

```http
POST /api/projects/{projectId}/foreshadowings
GET  /api/projects/{projectId}/foreshadowings
PUT  /api/foreshadowings/{id}
POST /api/foreshadowings/{id}/strengthen
POST /api/foreshadowings/{id}/payoff
```

### 9.7 任务

```http
POST /api/projects/{projectId}/tasks
GET  /api/projects/{projectId}/tasks
PUT  /api/tasks/{id}
POST /api/tasks/{id}/complete
```

### 9.8 上下文包

```http
POST /api/projects/{projectId}/context-packs
GET  /api/context-packs/{id}
POST /api/context-packs/{id}/preview
```

### 9.9 AI 写作

```http
POST /api/projects/{projectId}/ai/design-chapter
POST /api/projects/{projectId}/ai/write-chapter
POST /api/projects/{projectId}/ai/review-chapter
POST /api/projects/{projectId}/ai/extract-commit
POST /api/projects/{projectId}/ai/apply-commit
```

### 9.10 质量

```http
POST /api/chapters/{chapterId}/quality/review
GET  /api/chapters/{chapterId}/quality/reviews
POST /api/quality/issues/{issueId}/fix
```

### 9.11 去 AI 化

```http
POST /api/chapters/{chapterId}/deai/review
GET  /api/chapters/{chapterId}/deai/reviews
POST /api/deai/issues/{issueId}/rewrite
POST /api/deai/issues/{issueId}/apply
```

### 9.12 检索

```http
POST /api/projects/{projectId}/search/fulltext
POST /api/projects/{projectId}/search/vector
POST /api/projects/{projectId}/search/hybrid
```

---

## 10. 前端页面总览

左侧菜单：

```text
项目总览
小说圣经
章节管理
章节版本
角色管理
角色状态
人物关系
剧情线
时间线
伏笔管理
读者期待
任务中心
上下文包
AI 写作
质量审稿
去 AI 化
检索中心
系统设置
```

### 10.1 AI 写作页

功能：

- 选择项目。
- 选择章节。
- 选择写作任务。
- 生成上下文包。
- 预览上下文包。
- 生成章节设计卡。
- 生成正文。
- 查看 Chapter Commit。
- 应用状态更新。

### 10.2 质量审稿页

功能：

- 查看章节文本。
- 查看质量评分。
- 查看质量问题。
- 生成修改任务。
- 触发局部重写。
- 二次审稿。

### 10.3 去 AI 化页

功能：

- 查看 AI 味评分。
- 查看套话、模板句、过度解释、对话同质化问题。
- 局部重写。
- 原文 / 修订文对比。
- 事实一致性检查。
- 应用修改生成新版本。

### 10.4 剧情状态页

功能：

- 当前剧情状态。
- 当前角色状态。
- 未回收伏笔。
- 正在推进剧情线。
- 下一章任务。

---

## 11. 上下文包结构

上下文包建议格式：

```md
# 本次 AI 任务上下文包

## 一、任务说明
- 项目：
- 章节：
- 任务类型：
- 本章目标：

## 二、小说最高规则
来自 novel_bible 中 locked 或 priority 高的规则。

## 三、当前剧情状态
来自 current_state / 最近章节摘要。

## 四、相关角色状态
列出本章涉及角色的当前状态、认知和语言风格。

## 五、相关伏笔
列出本章需要埋设、强化、半揭示或回收的伏笔。

## 六、相关剧情线
列出主线、支线、人物线当前状态。

## 七、最近章节摘要
默认读取最近 3-5 章摘要。

## 八、相关历史片段
来自全文检索和向量检索。

## 九、禁止事项
本章不能违反的设定、伏笔、人物认知和剧情限制。

## 十、输出要求
要求 AI 输出章节计划、正文、Chapter Commit JSON。
```

---

## 12. Chapter Commit JSON Schema

```json
{
  "chapterNo": 128,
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

---

## 13. AI Worker 任务类型

```text
GENERATE_CONTEXT_PACK
GENERATE_CHAPTER_DESIGN
GENERATE_SCENE_CARDS
GENERATE_CHAPTER_CONTENT
EXTRACT_CHAPTER_COMMIT
QUALITY_REVIEW_CHAPTER
DEAI_REVIEW_CHAPTER
DEAI_REWRITE_ISSUE
FACT_CONSISTENCY_CHECK
BUILD_EMBEDDING
GENERATE_SUMMARY
```

---

## 14. 开发阶段规划

### 第一阶段：MVP

目标：跑通核心闭环。

范围：

```text
项目管理
小说圣经
章节管理
章节版本
角色档案
角色状态
伏笔管理
任务中心
上下文包生成
AI 写章节
Chapter Commit
基础质量检查
基础去 AI 化检测
```

### 第二阶段：质量系统增强

增加：

```text
章节设计卡
场景卡
多维质量审稿
修改任务
二次审稿
质量门禁
人物关系日志
读者期待管理
```

### 第三阶段：检索与 1000 万字优化

增加：

```text
OpenSearch
MinIO
批量摘要重建
上下文预算控制
混合检索
样章向量检索
上下文重排
```

### 第四阶段：平台化

增加：

```text
多模型调度
多用户权限
项目备份恢复
团队协作
导出发布
审计日志
```

---

## 15. MVP 最小功能清单

第一版优先完成 12 个功能：

```text
1. 小说项目
2. 小说圣经
3. 章节管理
4. 章节版本
5. 角色档案
6. 角色状态
7. 伏笔管理
8. 任务中心
9. 上下文包生成
10. AI 写章节
11. Chapter Commit
12. 基础质量 + 去 AI 化检测
```

---

## 16. 最终总结

完整系统不是一个“AI 写作按钮”，而是：

```text
小说长期记忆系统
+
剧情状态管理系统
+
上下文装配系统
+
AI 写作生产系统
+
质量审稿系统
+
去 AI 化系统
+
版本 / 任务 / 发布管理系统
```

核心闭环：

```text
写作任务
   ↓
上下文包
   ↓
章节设计
   ↓
正文生成
   ↓
质量审稿
   ↓
去 AI 化
   ↓
事实检查
   ↓
定稿
   ↓
Chapter Commit
   ↓
更新长期记忆
   ↓
生成下一批任务
```

只有完成这个闭环，系统才有能力支撑 1000 万字级别的长篇创作。
