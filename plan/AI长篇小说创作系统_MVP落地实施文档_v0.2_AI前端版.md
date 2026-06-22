# AI 长篇小说创作系统 MVP 落地实施文档

> 版本：v0.2  
> 日期：2026-06-22  
> 实施目标：先跑通“长期记忆 + 上下文包 + AI 写章 + Chapter Commit + 基础质量检查 + 去 AI 化检查”的核心闭环。  
> 技术方向：Spring Boot + PostgreSQL + pgvector + Redis + Python AI Worker + Next.js + React + shadcn/ui + Vercel AI SDK

---



## 0. v0.2 更新说明

本版主要根据“前端更 AI 化”的方向更新实施方案。

核心调整：

```text
1. 前端从传统 Vue / React 后台路线，明确改为 Next.js + React AI 工作台路线。
2. UI 组件从 Arco / Element / TDesign 倾向，改为 shadcn/ui + Tailwind CSS。
3. AI 交互增加 Vercel AI SDK，用于流式生成、工具调用、AI 状态展示。
4. 右侧 AI Copilot 面板作为核心交互，不再只是普通聊天框。
5. 章节编辑器采用 Tiptap，Prompt / 上下文包 / Chapter Commit 使用 Monaco Editor。
6. 页面形态从“后台管理系统”升级为“AI 创作工作台”。
7. 开发排期增加前端 AI 工作台、流式任务步骤、Copilot 面板、审稿卡片等内容。
```

本版仍然保持后端核心架构不变：

```text
Spring Boot + PostgreSQL + pgvector + Redis + Python AI Worker
```

变化主要集中在前端产品形态和 AI 交互层。


## 1. MVP 目标

第一版不追求完整平台化，也不追求一步支撑全部 1000 万字能力。

MVP 的目标是跑通最小闭环：

```text
创建小说项目
  ↓
维护小说圣经
  ↓
维护角色状态和伏笔
  ↓
创建写作任务
  ↓
生成上下文包
  ↓
AI 生成章节正文
  ↓
AI 生成 Chapter Commit
  ↓
基础质量检查
  ↓
基础去 AI 化检测
  ↓
用户确认
  ↓
系统更新长期记忆
```

MVP 成功标准：

- 能创建小说项目。
- 能维护小说核心设定。
- 能维护角色档案、角色状态和伏笔。
- 能创建写作任务。
- 能自动生成上下文包。
- 能调用 AI 生成章节。
- 能要求 AI 输出结构化 Chapter Commit。
- 能把 Chapter Commit 应用到角色状态、伏笔、任务、摘要。
- 能生成基础质量报告。
- 能生成基础 AI 味检测报告。
- 能保存章节版本。

---

## 2. MVP 功能范围

### 2.1 必须实现

| 功能 | 说明 |
|---|---|
| 项目管理 | 创建、查看、编辑小说项目 |
| 小说圣经 | 管理世界观、设定、文风、禁忌规则 |
| 章节管理 | 创建章节、查看章节、保存正文 |
| 章节版本 | 保存初稿、修改版、定稿 |
| 角色档案 | 保存角色基础信息、动机、秘密、语言风格 |
| 角色状态 | 保存角色当前位置、身体状态、心理状态、已知信息 |
| 伏笔管理 | 保存伏笔编号、状态、预计回收章节 |
| 任务中心 | 创建写作任务、修改任务、伏笔任务 |
| 上下文包 | 根据任务自动装配上下文 |
| AI 写章 | 根据上下文包生成章节正文 |
| Chapter Commit | 提取并应用结构化状态更新 |
| 基础质量检查 | 检查剧情推进、人物动机、连续性 |
| 基础去 AI 化检测 | 检查套话、解释感、模板句 |
| 检索 | 基础关键词检索 + pgvector 语义检索 |
| Worker | 负责 AI 调用、摘要、抽取、检测 |

### 2.2 暂不实现

| 功能 | 延后原因 |
|---|---|
| 复杂知识图谱 | 第一版成本高 |
| 多模型调度 | 先用一个模型跑通 |
| OpenSearch | 第一版可先用 PostgreSQL 全文索引 |
| 多用户权限 | 单用户 / 管理员模式先跑通 |
| Tauri 桌面端 | 先做 Web 管理后台 |
| 读者期待系统 | 第二阶段再做 |
| 人物关系图谱 | 第二阶段再做 |
| 自动发布 | 后期再做 |

---

## 3. 技术架构

### 3.1 MVP 架构

```text
Next.js + React AI 工作台
   ↓
shadcn/ui + Tailwind CSS + assistant-ui
   ↓
Vercel AI SDK 流式交互层
   ↓
Spring Boot Backend
   ↓
PostgreSQL + pgvector
   ↓
Redis
   ↓
Python AI Worker
   ↓
LLM Provider
```

### 3.2 组件职责

| 组件 | 职责 |
|---|---|
| 前端 | AI 工作台、章节编辑器、Copilot 面板、审稿卡片、版本对比 |
| Spring Boot | 业务 API、权限、数据库操作、任务创建、SSE / WebSocket 网关可选 |
| PostgreSQL | 保存项目、章节、角色、伏笔、任务、版本 |
| pgvector | 保存文本 embedding，支持语义检索 |
| Redis | 异步任务队列、任务状态缓存 |
| Python Worker | 调用 AI、抽取 JSON、生成摘要、做检测 |
| LLM Provider | 生成、审稿、抽取、重写 |

---



### 3.3 前端技术栈更新

MVP 前端明确采用 AI 产品路线：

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
TanStack Query
Zustand
React Flow
Recharts
```

各技术职责：

| 技术 | 作用 |
|---|---|
| Next.js | 前端主框架，适合 AI 产品和复杂工作台 |
| React | 组件化 UI 开发 |
| TypeScript | 类型约束，降低复杂页面维护成本 |
| Tailwind CSS | 快速实现现代 AI 产品视觉 |
| shadcn/ui | 高质感 UI 组件，适合 AI 工作台 |
| Vercel AI SDK | 流式生成、聊天、工具调用、AI 状态展示 |
| assistant-ui | 右侧 Copilot / ChatGPT 风格助手面板 |
| Tiptap | 小说正文富文本编辑器 |
| Monaco Editor | Prompt、上下文包、Chapter Commit JSON 编辑 |
| TanStack Query | API 请求、缓存、刷新状态 |
| Zustand | 页面局部状态、AI 面板状态、编辑器状态 |
| React Flow | 剧情线、伏笔链、任务流可视化 |
| Recharts | 质量评分、AI 味评分、任务统计 |

前端不再按传统后台表格优先设计，而是按以下产品形态设计：

```text
AI Command Center
AI Writing Studio
AI Copilot Panel
Chapter Editor
Quality Review Cards
De-AI Review Cards
Chapter Commit Review
Context Pack Preview
```


## 4. 项目结构

建议仓库结构：

```text
novel-memory-engine/
├─ backend-springboot/
│  ├─ src/main/java/com/example/novel/
│  │  ├─ controller/
│  │  ├─ service/
│  │  ├─ domain/
│  │  ├─ repository/
│  │  ├─ dto/
│  │  ├─ enums/
│  │  └─ config/
│  └─ pom.xml
├─ ai-worker-python/
│  ├─ app/
│  │  ├─ main.py
│  │  ├─ jobs/
│  │  ├─ llm/
│  │  ├─ prompts/
│  │  ├─ extractors/
│  │  ├─ reviewers/
│  │  └─ embeddings/
│  └─ requirements.txt
├─ frontend-next/
│  ├─ app/
│  │  ├─ projects/
│  │  ├─ writing-studio/
│  │  ├─ chapters/
│  │  ├─ characters/
│  │  ├─ foreshadowings/
│  │  ├─ tasks/
│  │  ├─ quality-review/
│  │  ├─ deai-review/
│  │  └─ settings/
│  ├─ components/
│  │  ├─ layout/
│  │  ├─ ai/
│  │  ├─ editor/
│  │  ├─ review/
│  │  ├─ commit/
│  │  ├─ timeline/
│  │  └─ charts/
│  ├─ lib/
│  │  ├─ api/
│  │  ├─ ai/
│  │  ├─ stores/
│  │  └─ utils/
│  ├─ package.json
│  └─ next.config.ts
├─ docs/
│  ├─ 蓝图.md
│  └─ 实施文档.md
└─ docker-compose.yml
```

---



### 4.1 前端核心组件

```text
AiCopilotPanel             右侧 AI 助手面板
StreamingTaskSteps         流式任务步骤展示
ContextPackPreview         上下文包预览
ChapterEditor              章节正文编辑器
ChapterPlanCard            章节计划卡
QualityIssueCard           质量问题卡片
AiFlavorIssueCard          去 AI 化问题卡片
ChapterCommitReview        Chapter Commit 可视化审核
ForeshadowingRiskCard      伏笔风险卡片
CharacterStateCard         角色状态卡片
VersionCompareView         版本对比视图
PromptEditor               Prompt 编辑器
JsonSchemaEditor           JSON / Commit 编辑器
```

### 4.2 前端 package 建议

```json
{
  "dependencies": {
    "next": "latest",
    "react": "latest",
    "react-dom": "latest",
    "typescript": "latest",
    "tailwindcss": "latest",
    "@tanstack/react-query": "latest",
    "zustand": "latest",
    "ai": "latest",
    "assistant-ui": "latest",
    "@tiptap/react": "latest",
    "@tiptap/starter-kit": "latest",
    "@monaco-editor/react": "latest",
    "reactflow": "latest",
    "recharts": "latest",
    "lucide-react": "latest",
    "clsx": "latest",
    "tailwind-merge": "latest"
  }
}
```

说明：实际项目中版本号应固定，不建议生产环境长期使用 latest。


## 5. 数据库设计

### 5.1 初始化扩展

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

---

### 5.2 项目表

```sql
CREATE TABLE novel_project (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    genre VARCHAR(100),
    style TEXT,
    target_words BIGINT,
    current_words BIGINT DEFAULT 0,
    status VARCHAR(50) DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.3 小说圣经表

```sql
CREATE TABLE novel_bible (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    section_type VARCHAR(100) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    priority INT DEFAULT 0,
    is_locked BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

section_type：

```text
core_setting
world_rule
cultivation_system
style_rule
forbidden_rule
theme
character_rule
plot_rule
```

---

### 5.4 章节表

```sql
CREATE TABLE novel_chapter (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    volume_no INT,
    chapter_no INT NOT NULL,
    title VARCHAR(255),
    content TEXT,
    word_count INT DEFAULT 0,
    summary TEXT,
    status VARCHAR(50) DEFAULT 'draft',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, chapter_no)
);
```

---

### 5.5 章节版本表

```sql
CREATE TABLE novel_chapter_version (
    id BIGSERIAL PRIMARY KEY,
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_no INT NOT NULL,
    version_type VARCHAR(100),
    content TEXT NOT NULL,
    change_summary TEXT,
    quality_score INT,
    status VARCHAR(50) DEFAULT 'active',
    created_by VARCHAR(100),
    created_at TIMESTAMP DEFAULT NOW()
);
```

version_type：

```text
draft
reviewed
revised
deai
polished
final
```

---

### 5.6 角色表

```sql
CREATE TABLE novel_character (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    name VARCHAR(255) NOT NULL,
    alias TEXT,
    role_type VARCHAR(100),
    description TEXT,
    personality TEXT,
    motivation TEXT,
    secrets TEXT,
    speech_style TEXT,
    dialogue_style TEXT,
    forbidden_changes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.7 角色状态表

```sql
CREATE TABLE novel_character_state (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    character_id BIGINT NOT NULL REFERENCES novel_character(id),
    chapter_no INT,
    current_location VARCHAR(255),
    physical_state TEXT,
    mental_state TEXT,
    known_information TEXT,
    unknown_information TEXT,
    relationship_state TEXT,
    current_goal TEXT,
    status_note TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.8 伏笔表

```sql
CREATE TABLE novel_foreshadowing (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    code VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    type VARCHAR(100),
    planted_chapter_no INT,
    current_status VARCHAR(50),
    expected_payoff_chapter_no INT,
    actual_payoff_chapter_no INT,
    payoff_method TEXT,
    related_characters TEXT,
    related_items TEXT,
    risk_level VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, code)
);
```

current_status：

```text
未埋设
已埋设
已强化
半揭示
已回收
废弃
冲突
```

---

### 5.9 剧情线表

```sql
CREATE TABLE novel_plot_thread (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    code VARCHAR(50),
    title VARCHAR(255),
    thread_type VARCHAR(100),
    description TEXT,
    start_chapter_no INT,
    expected_end_chapter_no INT,
    actual_end_chapter_no INT,
    current_status VARCHAR(50),
    related_characters TEXT,
    related_foreshadowings TEXT,
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.10 任务表

```sql
CREATE TABLE novel_task (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    task_type VARCHAR(100),
    title VARCHAR(255),
    description TEXT,
    priority VARCHAR(50) DEFAULT 'medium',
    status VARCHAR(50) DEFAULT 'pending',
    related_chapter_no INT,
    related_character_ids TEXT,
    related_foreshadowing_ids TEXT,
    due_chapter_no INT,
    result TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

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

---

### 5.11 上下文包表

```sql
CREATE TABLE novel_context_pack (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    task_id BIGINT REFERENCES novel_task(id),
    chapter_no INT,
    title VARCHAR(255),
    content TEXT,
    token_estimate INT,
    status VARCHAR(50) DEFAULT 'created',
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.12 上下文包明细表

```sql
CREATE TABLE novel_context_pack_item (
    id BIGSERIAL PRIMARY KEY,
    context_pack_id BIGINT NOT NULL REFERENCES novel_context_pack(id),
    item_type VARCHAR(100),
    source_type VARCHAR(100),
    source_id BIGINT,
    title VARCHAR(255),
    content TEXT,
    priority INT DEFAULT 0,
    token_estimate INT,
    created_at TIMESTAMP DEFAULT NOW()
);
```

item_type：

```text
bible
current_state
task
character_state
foreshadowing
plot_thread
recent_summary
history_chunk
style_rule
forbidden_rule
output_schema
```

---

### 5.13 Chapter Commit 表

```sql
CREATE TABLE novel_chapter_commit (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    commit_json JSONB NOT NULL,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    applied_at TIMESTAMP
);
```

---

### 5.14 质量审稿表

```sql
CREATE TABLE novel_quality_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    review_type VARCHAR(100),
    score INT,
    summary TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.15 质量问题表

```sql
CREATE TABLE novel_quality_issue (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES novel_quality_review(id),
    issue_type VARCHAR(100),
    severity VARCHAR(50),
    location TEXT,
    description TEXT,
    suggestion TEXT,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.16 作者文风画像表

```sql
CREATE TABLE novel_author_style_profile (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    style_name VARCHAR(255),
    description TEXT,
    sentence_rhythm TEXT,
    dialogue_style TEXT,
    narration_style TEXT,
    emotion_style TEXT,
    action_style TEXT,
    preferred_patterns TEXT,
    forbidden_patterns TEXT,
    good_samples TEXT,
    bad_samples TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.17 禁用词 / 慎用词表

```sql
CREATE TABLE novel_forbidden_phrase (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    phrase TEXT NOT NULL,
    phrase_type VARCHAR(100),
    severity VARCHAR(50),
    max_count_per_chapter INT DEFAULT 0,
    replacement_strategy TEXT,
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.18 AI 味检测报告表

```sql
CREATE TABLE novel_ai_flavor_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    ai_flavor_score INT,
    cliche_score INT,
    explanation_score INT,
    rhythm_score INT,
    dialogue_score INT,
    emotion_score INT,
    summary TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.19 AI 味问题表

```sql
CREATE TABLE novel_ai_flavor_issue (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES novel_ai_flavor_review(id),
    issue_type VARCHAR(100),
    severity VARCHAR(50),
    location TEXT,
    original_text TEXT,
    problem TEXT,
    suggestion TEXT,
    revised_text TEXT,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
```

---

### 5.20 Embedding 表

```sql
CREATE TABLE novel_embedding (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    target_type VARCHAR(50),
    target_id BIGINT,
    chunk_text TEXT,
    embedding VECTOR(1536),
    metadata JSONB,
    created_at TIMESTAMP DEFAULT NOW()
);
```

---

## 6. 后端 Service 拆分

Spring Boot Service：

```text
ProjectService
BibleService
ChapterService
ChapterVersionService
CharacterService
CharacterStateService
ForeshadowingService
PlotThreadService
TaskService
ContextPackService
AiWritingService
ChapterCommitService
QualityReviewService
DeAiReviewService
EmbeddingService
SearchService
```

Controller：

```text
ProjectController
BibleController
ChapterController
CharacterController
ForeshadowingController
TaskController
ContextPackController
AiWritingController
QualityController
DeAiController
SearchController
```

---

## 7. 核心 API 设计

### 7.1 创建写作任务

```http
POST /api/projects/{projectId}/tasks
```

请求：

```json
{
  "taskType": "write_chapter",
  "title": "写第 128 章",
  "description": "主角潜入青州府暗牢，强化黑色断剑伏笔，但不能揭示断剑真相。",
  "priority": "high",
  "relatedChapterNo": 128,
  "relatedForeshadowingIds": "F023"
}
```

返回：

```json
{
  "id": 1001,
  "status": "pending"
}
```

---

### 7.2 生成上下文包

```http
POST /api/projects/{projectId}/context-packs
```

请求：

```json
{
  "taskId": 1001,
  "chapterNo": 128
}
```

返回：

```json
{
  "contextPackId": 88,
  "tokenEstimate": 18500,
  "status": "created"
}
```

---

### 7.3 生成章节正文

```http
POST /api/projects/{projectId}/ai/write-chapter
```

请求：

```json
{
  "contextPackId": 88,
  "chapterNo": 128,
  "mode": "draft"
}
```

返回：

```json
{
  "chapterId": 1280,
  "versionId": 3001,
  "status": "draft_created"
}
```

---

### 7.4 提取 Chapter Commit

```http
POST /api/projects/{projectId}/ai/extract-commit
```

请求：

```json
{
  "chapterId": 1280,
  "versionId": 3001
}
```

返回：

```json
{
  "commitId": 501,
  "status": "pending"
}
```

---

### 7.5 应用 Chapter Commit

```http
POST /api/projects/{projectId}/ai/apply-commit
```

请求：

```json
{
  "commitId": 501
}
```

返回：

```json
{
  "status": "applied",
  "updated": {
    "characterStates": 2,
    "foreshadowings": 1,
    "tasks": 2,
    "summaries": 1
  }
}
```

---

### 7.6 基础质量检查

```http
POST /api/chapters/{chapterId}/quality/review
```

请求：

```json
{
  "versionId": 3001,
  "reviewMode": "basic"
}
```

返回：

```json
{
  "reviewId": 701,
  "score": 78,
  "issueCount": 5
}
```

---

### 7.7 去 AI 化检测

```http
POST /api/chapters/{chapterId}/deai/review
```

请求：

```json
{
  "versionId": 3001,
  "reviewMode": "basic"
}
```

返回：

```json
{
  "reviewId": 801,
  "aiFlavorScore": 66,
  "issueCount": 7
}
```

---

## 8. 上下文包生成规则

### 8.1 输入

```text
projectId
taskId
chapterNo
```

### 8.2 查询顺序

```text
1. 小说圣经中 is_locked = true 或 priority 高的内容
2. 本章任务
3. 最近 3 章摘要
4. 相关角色状态
5. 未回收伏笔
6. 相关剧情线
7. 文风画像
8. 禁用词 / 慎用词
9. 向量检索相关历史片段
10. 输出格式要求
```

### 8.3 上下文预算

MVP 建议控制在：

```text
小说圣经：3000 - 6000 字
当前状态：1000 - 3000 字
本章任务：500 - 1500 字
角色状态：1000 - 5000 字
伏笔：500 - 3000 字
最近摘要：2000 - 8000 字
历史片段：2000 - 12000 字
输出格式：1000 - 3000 字
```

总计：

```text
1 万 - 4 万字
```

---

## 9. AI Prompt 模板

### 9.1 章节正文生成 Prompt

```md
你是本小说项目的长期写作助手。

请严格依据下面的上下文包写作，不得随意新增重大设定，不得改变角色当前认知，不得提前回收伏笔。

{context_pack}

请输出：

1. 本章章节计划
2. 本章正文
3. Chapter Commit JSON

写作要求：
- 遵守小说圣经。
- 遵守角色状态。
- 遵守伏笔状态。
- 遵守本章禁止事项。
- 人物行为必须有动机。
- 每章必须有有效剧情推进。
- 结尾需要留下自然钩子，但不要使用模板化悬念句。
```

---

### 9.2 Chapter Commit 抽取 Prompt

```md
你是小说状态抽取器。

请从章节正文中抽取结构化状态更新。

要求：
- 只抽取正文中已经发生的事实。
- 不要猜测。
- 不要新增设定。
- 不要把暗示当成已经确认的事实。
- 输出 JSON。

章节正文：
{chapter_content}

输出格式：
{chapter_commit_schema}
```

---

### 9.3 基础质量检查 Prompt

```md
你是小说审稿编辑。

请检查本章质量：

1. 是否有明确剧情推进
2. 人物行为是否有动机
3. 是否违反前文状态
4. 是否有节奏拖沓
5. 是否有有效冲突
6. 结尾是否有下一章期待
7. 是否存在明显逻辑问题

输出 JSON：
{
  "score": 0,
  "summary": "",
  "issues": [
    {
      "issueType": "",
      "severity": "critical/high/medium/low",
      "location": "",
      "description": "",
      "suggestion": ""
    }
  ]
}
```

---

### 9.4 基础去 AI 化检测 Prompt

```md
你是小说文本编辑，负责检测文本中的 AI 味。

请检查：
1. 套话和模板句
2. 过度解释人物心理
3. 情绪表达过满
4. 对话是否像说明书
5. 句式是否重复
6. 是否缺少潜台词和留白
7. 是否结尾公式化

项目文风：
{style_profile}

章节文本：
{chapter_content}

输出 JSON：
{
  "aiFlavorScore": 0,
  "summary": "",
  "scores": {
    "clicheScore": 0,
    "explanationScore": 0,
    "rhythmScore": 0,
    "dialogueScore": 0,
    "emotionScore": 0
  },
  "issues": [
    {
      "issueType": "",
      "severity": "critical/high/medium/low",
      "location": "",
      "originalText": "",
      "problem": "",
      "suggestion": ""
    }
  ]
}
```

---



## 9A. 前端 AI 流式交互设计

### 9A.1 流式任务接口

推荐后端提供 SSE 或 WebSocket，用于展示 AI 工作流状态。

MVP 可先用 SSE：

```http
GET /api/ai/jobs/{{jobId}}/stream
```

事件示例：

```json
{{
  "type": "step",
  "status": "running",
  "message": "正在读取小说圣经……"
}}
```

```json
{{
  "type": "chunk",
  "target": "chapter_content",
  "content": "林照夜推开破庙的门……"
}}
```

```json
{{
  "type": "done",
  "status": "success",
  "versionId": 3001
}}
```

### 9A.2 前端流式展示组件

```text
StreamingTaskSteps
StreamingTextViewer
AiCopilotPanel
JobStatusBadge
```

### 9A.3 工具调用展示

AI 调用系统工具时，应在右侧 Copilot 面板展示：

```text
读取小说圣经
读取角色状态
检索伏笔
生成上下文包
生成正文
提取 Chapter Commit
```

这样用户能看到 AI 正在做什么，而不是等待一个黑盒结果。


## 10. Python Worker 设计

### 10.1 任务类型

```text
GENERATE_CONTEXT_PACK
GENERATE_CHAPTER_CONTENT
EXTRACT_CHAPTER_COMMIT
QUALITY_REVIEW_CHAPTER
DEAI_REVIEW_CHAPTER
BUILD_EMBEDDING
GENERATE_SUMMARY
```

### 10.2 Worker 流程

```text
Spring Boot 创建 job
  ↓
写入 Redis 队列
  ↓
Python Worker 消费 job
  ↓
调用后端 API 获取数据
  ↓
调用 LLM
  ↓
解析结果
  ↓
回写后端 API
```

---

## 11. 前端页面 MVP：AI 工作台路线

### 11.1 总体交互形态

MVP 前端不是传统后台，而是 AI 创作工作台。

核心布局：

```text
┌──────────────┬──────────────────────────┬──────────────────┐
│ 左侧导航      │ 中间创作区                 │ 右侧 AI Copilot   │
│              │                          │                  │
│ 项目          │ 章节正文编辑器              │ AI 流式状态       │
│ 章节          │ 章节计划                    │ 审稿建议          │
│ 任务          │ 上下文包预览                │ 去 AI 化问题      │
│ 伏笔          │ 版本对比                    │ 伏笔提醒          │
│ 角色状态      │ Chapter Commit              │ 一键局部重写      │
└──────────────┴──────────────────────────┴──────────────────┘
```

### 11.2 AI Command Center 首页

首页不做传统数据看板，而做 AI 创作指挥台。

展示：

```text
今日建议处理
待定稿章节
高风险伏笔
AI 味偏高章节
质量下降章节
待确认 Chapter Commit
未完成写作任务
最近剧情风险
```

卡片示例：

```text
AI 建议：
1. 第 128 章需要处理 3 个高风险质量问题。
2. F023 黑色断剑已经 28 章没有强化。
3. 第 126 章 AI 味评分 76，建议局部去 AI 化。
```

### 11.3 AI Writing Studio

这是 MVP 最核心页面。

功能：

```text
选择写作任务
生成上下文包
流式展示上下文装配过程
预览上下文包
生成章节计划
生成正文初稿
保存章节版本
提取 Chapter Commit
触发质量检查
触发去 AI 化检查
```

流式步骤示例：

```text
正在读取小说圣经……
正在读取角色状态……
正在检索相关伏笔……
正在检索历史片段……
正在生成上下文包……
正在生成章节计划……
正在写正文……
正在提取 Chapter Commit……
```

### 11.4 章节编辑器

采用 Tiptap。

功能：

```text
正文编辑
段落定位
问题高亮
局部重写
接受 / 拒绝 AI 修改
保存版本
查看版本历史
```

右侧可以联动显示：

```text
当前段落质量问题
当前段落 AI 味问题
相关角色状态
相关伏笔状态
AI 修改建议
```

### 11.5 上下文包预览页

中间使用普通 Markdown Preview，右侧使用 Monaco Editor 展示原始内容。

功能：

```text
查看上下文来源
查看 token 估算
查看每个 context item 的来源
手动移除低价值上下文
手动提高某些上下文优先级
重新生成上下文包
```

### 11.6 质量审稿页

不要只用表格，采用问题卡片。

卡片字段：

```text
问题类型
严重程度
问题位置
问题说明
修改建议
定位原文
让 AI 重写
忽略
标记已解决
```

### 11.7 去 AI 化审稿页

展示：

```text
AI Flavor Score
套话问题
过度解释问题
对话说明书化问题
句式重复问题
结尾模板化问题
```

每个问题提供：

```text
原文片段
问题原因
修改策略
AI 重写版本
事实一致性检查结果
应用 / 拒绝 / 重新生成
```

### 11.8 Chapter Commit 审核页

不要只展示 JSON，要做成可视化确认。

展示：

```text
本章摘要
事件更新
角色状态更新
伏笔状态更新
剧情线更新
新增任务
连续性风险
```

底部保留 Monaco Editor 展示原始 JSON。

操作：

```text
确认应用
编辑 JSON
拒绝
重新抽取
```

### 11.9 AI Copilot 面板

右侧常驻。

能力：

```text
查询剧情状态
查询角色知道什么
查询伏笔状态
解释当前质量问题
局部重写当前段落
生成下一步建议
分析章节风险
```

示例问题：

```text
女主现在知道主角真实身份了吗？
F023 黑色断剑现在是什么状态？
这段对话能不能更有潜台词？
第 128 章有哪些人设风险？
```

### 11.10 视觉风格

建议：

```text
深色侧边栏
浅色正文编辑区
右侧 AI Copilot 面板
卡片化审稿问题
低饱和紫蓝色点缀
流式状态动画
少用传统表格
多用卡片、时间线、步骤条、标签
```

参考方向：

```text
Cursor
Linear
Notion AI
ChatGPT Projects
Vercel v0
```


## 12. 开发排期建议

### 第 1 周：基础工程、数据库、前端脚手架

任务：

```text
1. 创建 Spring Boot 项目
2. 创建 PostgreSQL + pgvector
3. 创建 Redis
4. 建核心表
5. 创建 Next.js + React + TypeScript 前端项目
6. 初始化 Tailwind CSS + shadcn/ui
7. 创建 AI 工作台基础布局
8. 实现项目 / 小说圣经 / 章节 CRUD
```

交付：

```text
项目能启动
数据库可连接
Next.js 前端可访问
基础 AI 工作台布局可展示
项目和章节可创建
```

---

### 第 2 周：角色、伏笔、任务

任务：

```text
1. 角色档案 CRUD
2. 角色状态 CRUD
3. 伏笔 CRUD
4. 任务 CRUD
5. 前端对应页面
```

交付：

```text
能维护小说核心状态
能创建写作任务
```

---

### 第 3 周：上下文包与 AI 工作台雏形

任务：

```text
1. ContextPackService
2. 查询小说圣经
3. 查询任务
4. 查询角色状态
5. 查询伏笔
6. 查询最近章节摘要
7. 生成上下文包正文
8. 前端 ContextPackPreview
9. AI Writing Studio 三栏布局
10. StreamingTaskSteps 流式步骤组件
```

交付：

```text
输入任务后可生成上下文包
```

---

### 第 4 周：AI 写章、流式输出和版本

任务：

```text
1. Python Worker 基础框架
2. LLM Provider 接入
3. Vercel AI SDK 流式输出接入
4. 生成章节正文
5. 保存 chapter_version
6. Tiptap 章节编辑器
7. 前端展示初稿
8. 右侧 AI CopilotPanel 雏形
```

交付：

```text
能根据上下文包生成章节初稿
```

---

### 第 5 周：Chapter Commit

任务：

```text
1. 设计 Chapter Commit JSON Schema
2. AI 抽取 Chapter Commit
3. 保存 novel_chapter_commit
4. 用户确认页面
5. 应用 Commit 更新角色状态、伏笔、任务、摘要
```

交付：

```text
写完一章后能更新长期记忆
```

---

### 第 6 周：基础质量和去 AI 化

任务：

```text
1. 基础质量检查 Prompt
2. 保存 quality_review / quality_issue
3. 基础去 AI 化检查 Prompt
4. 保存 ai_flavor_review / ai_flavor_issue
5. QualityIssueCard 问题卡片
6. AiFlavorIssueCard 问题卡片
7. 原文定位和局部重写入口
```

交付：

```text
能对章节进行基础审稿和 AI 味检测
```

---

### 第 7 周：Embedding 和检索

任务：

```text
1. 章节摘要生成
2. embedding 入库
3. pgvector 检索
4. 关键词检索
5. 上下文包接入检索结果
```

交付：

```text
上下文包能引用历史相关内容
```

---

### 第 8 周：联调和演示

任务：

```text
1. 全流程联调
2. 修复状态更新 bug
3. 补充默认提示词
4. 补充默认禁用词
5. 准备演示小说项目
```

交付：

```text
完成 MVP 演示版本
```

---

## 13. docker-compose MVP

```yaml
version: "3.9"

services:
  postgres:
    image: pgvector/pgvector:pg16
    container_name: novel-postgres
    environment:
      POSTGRES_DB: novel_memory
      POSTGRES_USER: novel
      POSTGRES_PASSWORD: novel123
    ports:
      - "5432:5432"
    volumes:
      - ./data/postgres:/var/lib/postgresql/data

  redis:
    image: redis:7
    container_name: novel-redis
    ports:
      - "6379:6379"

  backend:
    build: ./backend-springboot
    container_name: novel-backend
    depends_on:
      - postgres
      - redis
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/novel_memory
      SPRING_DATASOURCE_USERNAME: novel
      SPRING_DATASOURCE_PASSWORD: novel123
      REDIS_HOST: redis
      REDIS_PORT: 6379

  frontend-next:
    build: ./frontend-next
    container_name: novel-frontend
    depends_on:
      - backend
    ports:
      - "3000:3000"
    environment:
      NEXT_PUBLIC_API_BASE_URL: http://localhost:8080

  ai-worker:
    build: ./ai-worker-python
    container_name: novel-ai-worker
    depends_on:
      - backend
      - redis
    environment:
      BACKEND_BASE_URL: http://backend:8080
      REDIS_HOST: redis
      REDIS_PORT: 6379
```

---

## 14. MVP 验收标准

### 14.1 功能验收

必须满足：

```text
1. 可以创建小说项目
2. 可以维护小说圣经
3. 可以创建角色和角色状态
4. 可以创建伏笔
5. 可以创建写作任务
6. 可以生成上下文包
7. 可以在 AI Writing Studio 中预览上下文包
8. 可以流式展示 AI 执行步骤
9. 可以调用 AI 生成章节
10. 可以保存章节版本
11. 可以抽取 Chapter Commit
12. 可以在可视化页面审核 Chapter Commit
13. 可以应用 Chapter Commit
14. 可以生成质量检查报告
15. 可以用卡片展示质量问题
16. 可以生成 AI 味检测报告
17. 可以用卡片展示去 AI 化问题
18. 右侧 AI Copilot 面板可查询剧情状态
```

### 14.2 质量验收

用一个测试项目，连续生成 5 章，检查：

```text
角色当前位置不能乱
角色已知信息不能乱
伏笔状态能更新
章节摘要能生成
下一章上下文能引用前文
质量问题能被识别
AI 味问题能被识别
```

### 14.3 技术验收

```text
接口稳定
数据库事务正确
Worker 可重复执行
AI 返回 JSON 解析失败时有重试
上下文包可预览
Chapter Commit 需要人工确认后才能应用
```

---

## 15. 风险与应对

| 风险 | 说明 | 应对 |
|---|---|---|
| AI 输出 JSON 不稳定 | Commit / 审稿输出可能格式错 | 使用 JSON Schema 校验 + 重试 |
| AI 擅自新增设定 | 可能破坏长期设定 | 小说圣经锁定 + 审核机制 |
| 状态抽取错误 | 会污染长期记忆 | Commit 必须人工确认 |
| 上下文过长 | 成本高、速度慢 | 上下文预算 + 优先级裁剪 |
| 伏笔遗漏 | 长篇容易丢伏笔 | 伏笔表 + due_chapter_no |
| 去 AI 化破坏事实 | 局部改写可能改变剧情 | 事实一致性检查 |
| 检索不准 | 向量召回可能偏 | 关键词 + 向量混合检索 |
| 一开始范围过大 | 项目失控 | MVP 只做核心闭环 |

---

## 16. 第一版开发顺序

严格建议按这个顺序：

```text
1. 数据库建表
2. Next.js + shadcn/ui 前端脚手架
3. AI 工作台三栏布局
4. 项目 / 小说圣经 / 章节 CRUD
5. 角色 / 角色状态 / 伏笔 CRUD
6. 任务中心
7. 上下文包生成
8. ContextPackPreview
9. Vercel AI SDK / SSE 流式步骤展示
10. AI 写章
11. Tiptap 章节编辑器
12. 章节版本
13. Chapter Commit
14. ChapterCommitReview 可视化审核
15. Commit 应用
16. 基础质量检查
17. QualityIssueCard
18. 基础去 AI 化检查
19. AiFlavorIssueCard
20. pgvector 检索
21. 右侧 AI CopilotPanel
22. 全流程联调
```

不要一开始就做多模型、复杂图谱、精美前端。

---

## 17. MVP 最终闭环

MVP 完成后，应能跑通：

```text
创建项目
  ↓
写入小说圣经
  ↓
添加角色和伏笔
  ↓
创建“写第 1 章”任务
  ↓
生成上下文包
  ↓
AI 写正文
  ↓
保存初稿版本
  ↓
质量检查
  ↓
AI 味检测
  ↓
AI 抽取 Chapter Commit
  ↓
用户确认应用
  ↓
系统更新角色状态、伏笔状态、任务、摘要
  ↓
创建下一章任务
```

这就是整个系统最小但完整的可用版本。
