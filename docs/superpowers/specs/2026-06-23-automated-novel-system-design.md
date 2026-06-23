# 自动化小说生成系统增强设计文档

- **日期**:2026-06-23
- **状态**:设计完成,待审阅
- **范围**:三阶段全景设计 + 三阶段详细实施计划
- **基线**:Spring Boot + PostgreSQL + pgvector + Redis + Python AI Worker + Next.js(现有三件套)
- **参考来源**:Node 脚本流水线(成熟算法将被 Java 重写迁移,Node 最终退役)

---

## 0. 背景与目标

### 0.1 现状诊断

当前 `AutomationService.runPipeline()` 是**单 Agent 直写**的简单三步流程:

```
writeChapter → review(quality + deai 并行) → commit extract + apply
```

**质量天花板根因**:没有大纲层,没有伏笔闭环,没有多候选竞争,没有本地 AI 味预筛。实测整本终审分约 5.8-7.0,远低于 plan 文档目标的 8.5。

### 0.2 Node 脚本已验证的成熟能力

Node 目录里的 `scripts/pipeline/` 流水线在真实项目(novels10-14)上跑通了完整闭环,核心成熟能力:

1. **多阶段流水线**:Planner → Outliner → Outline Reviewer → Writer → Reviewer → Coordinator
2. **伏笔台账**(`foreshadowing_ledger.py`):`[埋]/[收]F00X` 强约定 + `dangling_threads()` + critical_dangling=0 硬门禁
3. **本地确定性 AI 味检测**(`ai_flavor_detector.py`):12 种规则,不耗 API,在 reviewer 前预筛
4. **多候选赛马**(`outline_race`/`draft_race`):3 候选并行,达 8.5 分即发布,失败取最高分进入下一轮
5. **增量编辑**(`edit_diff.py`):reviewer 输出 edit ops,writer 局部定点修改而非重写,保留原文优点
6. **角色状态快照 + 成长弧线**跨章注入,消除人设漂移
7. **断点续传 + watchdog 看护 + 企业微信推送**:self-healing,支持长跑

### 0.3 总目标

将 Node 的成熟能力**Java 重写迁移**到 Spring Boot 后端,把 Automation 流水线从"单 Agent 直写"升级为"多阶段闭环",使整本终审分稳定达到 8.5+。Node 目录在能力迁移完成后归档。

### 0.4 阶段划分(对应优先级 + 范围收敛)

| 阶段 | 目标 | 核心交付 | 预期效果 |
|---|---|---|---|
| **阶段 0** | 运行基础设施 | pipeline_run / stage_run / ai_job 三张运维表 + 阶段级 checkpoint | 生产可观测性、可排查、可恢复 |
| **阶段 1A** | 大纲基础闭环 | novel_outline / outline_review / candidate 三张表 + Outliner + OutlineReviewer + outline_race | 单章大纲能赛马、过审、被 Writer 使用 |
| **阶段 1B** | 伏笔闭环 | novel_foreshadowing_ledger + ForeshadowingAudit + 补丁应用 | critical_dangling 门禁,无烂尾 |
| **阶段 2** | 去 AI 化增强 | AI 味本地检测(Java) + 增量编辑 + draft_race + 去AI化专项重写 | 单章 8→8.5+,消除 AI 塑料感 |
| **阶段 3** | 稳定运行 | BatchWatchdog + 断点续传增强 + 企业微信 + GateWatchdog | 支撑 1000 章长跑不停机 |

阶段一拆分为 1A/1B 是关键收敛:避免一次性把"大纲生成 + 大纲审查 + 大纲赛马 + 伏笔台账 + 伏笔门禁 + 伏笔补丁 + Automation 改造 + 前端"全做完导致调试失控。1A 验收通过后再做 1B。

**阶段 0 是新增**:在引入多阶段流水线前,先建立 pipeline_run/stage_run/ai_job 运行基础设施。否则阶段 1A 一旦多轮重试/赛马失败,根本无法排查"这次跑到哪、哪章哪个阶段失败、用了多少 token"。现有 `JobService` 完全在 Redis 中,无持久化,不适合作为多阶段流水线的审计底座。

---

## 1. 总体架构演进

### 1.1 流水线演进对比

**现状(单 Agent 直写)**:
```
writeChapter → quality/deai review → commit extract + apply
```

**演进后(8 阶段 + 3 门禁)**:
```
Planner(世界观/角色,可选)              ── 契约校验
   ↓
Outliner(逐章大纲,3 候选赛马)
   ↓
OutlineReviewer(大纲评分)               ── 门禁1: 大纲 ≥ outline_pass_score
   ↓
ForeshadowingAudit(伏笔台账对账)        ── 门禁2: critical_dangling = 0(模式A) / due_in_window = 0(模式B)
   ↓
Writer(正文,3 候选赛马 + 增量编辑)
   ↓
Reviewer(正文评分,含本地 AI 味预筛)     ── 门禁3: 正文 ≥ draft_pass_score + ai_flavor ≥ min
   ↓
QualityReview + DeAiReview(并行二次审稿)
   ↓
CommitExtractor + ApplyCommit(状态回写)
   ↓
BookReviewer(整本终审,8 维度加权)       ── 观察指标,阶段2后变硬门禁
```

**门槛均为配置项**(见 §7.5):阶段 1A/1B 用 8.0,阶段 2 升到 8.5。Planner 在阶段 1A 标注为"可选" — 世界观/角色可手工维护,不影响大纲闭环跑通。

### 1.2 组件职责(演进后)

| 组件 | 职责 |
|---|---|
| Spring Boot | 全部业务编排、状态管理、门禁判定、数据库事务、长期记忆、伏笔台账、AI 味本地检测(确定性)、增量编辑算法 |
| Python AI Worker | 仅保留 LLM 调用层:正文生成、大纲生成、审稿评分、commit 抽取、伏笔补丁生成、整本终审。**无业务逻辑** |
| PostgreSQL | 全部持久化:大纲、伏笔台账、候选、审查报告、章节、版本、commit |
| Redis | 任务队列(Worker 调度)、job 状态缓存 |
| Next.js | 批量生产控制台:启停、进度、Commit 验收、整本报告 |

### 1.3 Worker 调用边界(关键)

Node 的 LLM 调用经验表明:**业务逻辑放在 Worker 会导致职责混乱**。本次演进明确:

- Worker 只接收 `{prompt, model_params}`,返回 `{text}`
- 所有 prompt 装配、JSON 解析、契约校验、状态更新都在 Spring Boot
- Worker 不读数据库、不写数据库、不维护状态

---

## 2. 数据模型扩展

### 2.1 新增 7 张表(3 张运维 + 4 张业务)

#### 2.1.0 运维基础设施表(阶段 0,前置)

**`novel_pipeline_run`(流水线运行实例)** — 解决"这次批量跑到哪了、哪章失败、用了什么配置"

```sql
CREATE TABLE novel_pipeline_run (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    run_type VARCHAR(50) NOT NULL,       -- single_chapter / batch / book
    start_chapter_no INT,
    end_chapter_no INT,
    status VARCHAR(50) DEFAULT 'pending', -- pending/running/success/failed/stopped
    config_json JSONB,                   -- 本次运行使用的门槛/赛马数/lookahead 等配置快照
    current_chapter_no INT,
    current_stage VARCHAR(100),          -- planner/outline/outline_review/audit/draft/review/commit
    progress FLOAT DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX idx_pipeline_run_project ON novel_pipeline_run(project_id, status);
```

**`novel_pipeline_stage_run`(阶段执行记录)** — 解决"哪个阶段失败、重试几次、耗时多少"

```sql
CREATE TABLE novel_pipeline_stage_run (
    id BIGSERIAL PRIMARY KEY,
    pipeline_run_id BIGINT NOT NULL REFERENCES novel_pipeline_run(id),
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT,
    stage VARCHAR(100) NOT NULL,         -- outline/draft/review/commit/audit...
    status VARCHAR(50) DEFAULT 'pending',
    input_json JSONB,                    -- 阶段输入摘要(不含全文,避免膨胀)
    output_json JSONB,                   -- 阶段输出摘要(评分/候选数/verdict)
    error_message TEXT,
    retry_count INT DEFAULT 0,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX idx_stage_run_lookup ON novel_pipeline_stage_run(pipeline_run_id, chapter_no, stage);
```

**`novel_ai_job`(LLM 调用记录)** — 解决"prompt 装配错没、解析对没、token/cost 多少、哪个候选被采纳"。每次 LLM 调用都记一条。

```sql
CREATE TABLE novel_ai_job (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    pipeline_run_id BIGINT REFERENCES novel_pipeline_run(id),
    stage_run_id BIGINT REFERENCES novel_pipeline_stage_run(id),
    job_type VARCHAR(100) NOT NULL,      -- GENERATE_OUTLINE/REVIEW_OUTLINE/GENERATE_CHAPTER...
    model_name VARCHAR(100),
    prompt_code VARCHAR(100),            -- outline.v1 / review.outline.v2
    prompt_version VARCHAR(50),          -- 由 prompt 文件 hash 推导,保证可追溯
    input_json JSONB,                    -- prompt 输入摘要
    output_text TEXT,                    -- 原始 LLM 输出(便于排查解析失败)
    parsed_json JSONB,                   -- 解析后的结构化结果
    status VARCHAR(50) DEFAULT 'pending',
    error_message TEXT,
    retry_count INT DEFAULT 0,
    token_input INT,
    token_output INT,
    cost_estimate NUMERIC(12, 6),
    latency_ms BIGINT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX idx_ai_job_lookup ON novel_ai_job(project_id, job_type, status, created_at);
```

**设计约束**:
- `input_json`/`output_json`/`output_text` 只存摘要或排查必需内容,**不存完整章节正文**(正文在 chapter_version 表),避免表膨胀
- `novel_ai_job` 是排查的金钥匙:任何 LLM 调用解析失败,都能从 output_text 原文回溯
- Redis 的 JobService 仍保留作实时队列,持久化和审计走这三张表

#### 2.1.1 `novel_outline`(大纲表,阶段 1A)

对应 Node 的 `chapters/outline/chapter_XXXX.json`。

```sql
CREATE TABLE novel_outline (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT NOT NULL,
    version_no INT DEFAULT 1,           -- 重生成时递增
    title VARCHAR(255),
    summary TEXT NOT NULL,              -- 具体剧情摘要,非模板
    key_events JSONB NOT NULL,          -- 至少 3 条关键事件
    characters_involved JSONB,          -- 涉及角色名册
    location VARCHAR(255),
    mood VARCHAR(100),
    chapter_hook TEXT,                  -- 章末钩子(最后200字落点)
    foreshadowing_field TEXT,           -- [埋]描述(F001) / [收]F001 说明
    power_progression TEXT,
    story_beat VARCHAR(50),             -- catalyst/midpoint/all_is_lost/finale/dark_night
    emotional_arc TEXT,
    tension_points JSONB,
    chapter_goal TEXT,                  -- 目标与赌注
    payoff_design TEXT,                 -- 爽点链设计
    main_antagonist TEXT,
    status VARCHAR(50) DEFAULT 'draft', -- draft/reviewed/final/rejected
    overall_score FLOAT,
    review_json JSONB,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, chapter_no, version_no)
);
```

#### 2.1.2 `novel_foreshadowing_ledger`(伏笔台账,阶段 1B)

对应 Node 的 `reports/foreshadowing_ledger.json`。

**⚠️ 与现有 `novel_foreshadowing` 表的关系(必须明确,否则数据会乱)**:

| 表 | 定位 | 数据来源 | 是否可被自动覆盖 |
|---|---|---|---|
| `novel_foreshadowing`(已存在) | **用户业务主数据** | 人工维护 | 否 |
| `novel_foreshadowing_ledger`(新增) | **流水线运行台账** | Outliner 解析大纲、Audit 全量重建 | 是 |

二者通过 `project_id + thread_id`(ledger)↔ `project_id + code`(foreshadowing)关联。`novel_foreshadowing` 的人工主数据是 ground truth,流水线只读不改;`ledger` 是自动化产物,可随时从大纲重建。

```sql
CREATE TABLE novel_foreshadowing_ledger (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    thread_id VARCHAR(20) NOT NULL,     -- F001, F002 ... 与 novel_foreshadowing.code 对齐
    planted_at_chapter INT NOT NULL,
    setup TEXT NOT NULL,                -- 埋设描述
    category VARCHAR(50) NOT NULL,      -- character_internal/plot_mystery/world_rule/power_system/relationship
    priority VARCHAR(20) NOT NULL,      -- critical/major/minor
    layer VARCHAR(20) DEFAULT 'meso',   -- macro/meso/micro
    status VARCHAR(50) DEFAULT 'planted', -- planted/planned_resolution/resolved/dangling
    must_resolve_by INT NOT NULL,       -- 最迟回收章(按类别推算)
    resolved_at INT,
    resolution_plan TEXT,
    resolved_in_outline BOOLEAN DEFAULT FALSE,
    source VARCHAR(20) DEFAULT 'auto',  -- auto(流水线扫描)/manual(人工同步自 foreshadowing)
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, thread_id)
);
```

#### 2.1.3 `novel_generation_candidate`(候选赛马记录)

对应 Node 的 `logs/outline_candidates/` 和 `logs/draft_candidates/`。

```sql
CREATE TABLE novel_generation_candidate (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT NOT NULL,
    stage VARCHAR(20) NOT NULL,         -- outline/draft
    round_no INT DEFAULT 1,             -- 分析轮次
    attempt_no INT DEFAULT 1,           -- 同一轮内的尝试
    candidate_no INT DEFAULT 1,         -- 候选编号(赛马)
    content TEXT,                       -- 候选内容(大纲 JSON 或正文)
    review_score FLOAT,
    review_json JSONB,
    is_promoted BOOLEAN DEFAULT FALSE,  -- 是否被采纳为正式产物
    failure_reason TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX idx_candidate_lookup ON novel_generation_candidate(project_id, chapter_no, stage, round_no);
```

#### 2.1.4 `novel_outline_review`(大纲审查报告)

对应 Node 的 `chapters/outline_review/chapter_XXXX_review.json`。

```sql
CREATE TABLE novel_outline_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    outline_id BIGINT REFERENCES novel_outline(id),
    chapter_no INT NOT NULL,
    round_no INT DEFAULT 1,
    candidate_no INT DEFAULT 1,         -- 对应候选编号
    overall_score FLOAT,
    verdict VARCHAR(50),                -- 通过/需修改/需重写
    strengths JSONB,                    -- 最多 1 条
    weaknesses JSONB,                   -- 最多 1 条
    suggestions JSONB,                  -- 最多 1 条
    continuity_issues JSONB,
    edits JSONB,                        -- edit ops(增量修改)
    local_analysis JSONB,               -- 本地确定性分析
    status VARCHAR(50) DEFAULT 'completed',
    created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.2 现有表的微调

- `novel_chapter_version`:增加 `edit_ops_applied JSONB`(记录增量编辑历史)
- `novel_quality_review`:增加 `local_ai_flavor JSONB`(本地检测结果快照)
- `novel_task`:增加 `task_stage VARCHAR(50)`(标记流水线阶段:planner/outline/writer/...)

### 2.3 关键约定(沿用 Node 经验)

1. **伏笔字段强约定**(机器可解析):
   - 埋设:`[埋]战无双杀气失控(F007)`
   - 回收:`[收]F003 苏长空身世之谜——揭示为混沌投射`
2. **must_resolve_by 按类别推算**:
   - character_internal:planted + 总章数 × 40%
   - plot_mystery:中点(midpoint)之前
   - world_rule:finale 之前(95%)
   - power_system:planted + 总章数 × 60%
   - relationship:planted + 总章数 × 25%
3. **大纲结构硬要求**:`summary` 必须具体,`key_events` 至少 3 条,`foreshadowing_field`/`power_progression` 不得为空。结构不完整视为不合格,不得落盘。

---

## 3. 阶段 0 详细设计 — 运行基础设施(前置)

### 3.0 目标

在引入多阶段流水线前,先建立可观测、可排查、可恢复的运行底座。不做这步,后续 1A/1B 多轮重试和赛马一旦失败根本无法排查。

### 3.1 PipelineRunService(流水线运行编排)

```java
class PipelineRunService {
    Long startRun(projectId, runType, startNo, endNo, config);  // 建 pipeline_run
    Long startStage(runId, chapterNo, stage);                   // 建 stage_run
    void completeStage(stageRunId, outputSummary);              // 标记阶段成功
    void failStage(stageRunId, error);                          // 标记阶段失败
    void updateRunProgress(runId, chapterNo, stage);            // 更新当前进度
    PipelineRun resumeFromCheckpoint(runId);                    // 断点续传
}
```

### 3.2 CheckpointService(阶段级断点)

从阶段 0 就要有的最小 checkpoint(不是阶段 3 才做)。每章每阶段完成时写检查点:

```
planner_done          — 世界观/角色就绪
outline_approved      — 本章大纲过审
foreshadowing_audited — 伏笔门禁通过(阶段 1B)
draft_done            — 正文生成完成
commit_applied        — 长期记忆已更新
```

重启后 `resumeFromCheckpoint()` 从最近检查点恢复,不重做已完成阶段。

### 3.3 AiJobRecorder(LLM 调用记录器)

封装在 Worker 调用层,Aromatically 记录每次 LLM 调用:

```java
AiJobRecord record = aiJobRecorder.start(jobType, promptCode, promptVersion, input);
try {
    String output = workerClient.callLlm(prompt, modelParams);
    ParsedJson parsed = parseJson(output);
    record.complete(output, parsed, tokens, latencyMs);
} catch (Exception e) {
    record.fail(e);
}
```

### 3.4 阶段 0 交付清单

**新建 Java 类**:
- `domain/NovelPipelineRun.java`, `NovelPipelineStageRun.java`, `NovelAiJob.java`
- `repository/PipelineRunRepository.java`, `PipelineStageRunRepository.java`, `AiJobRepository.java`
- `service/PipelineRunService.java`, `CheckpointService.java`, `AiJobRecorder.java`
- `dto/PipelineRunDto.java`, `StageRunDto.java`, `AiJobDto.java`

**改造**:
- `JobService`:Redis 仍作队列,但 createJob 时同步建 pipeline_run;job 完成时回写持久化状态
- `AutomationService`:每次 stage 调用包到 startStage/completeStage 里

**数据库**:3 张运维表(见 §2.1.0)

### 3.5 阶段 0 验收标准

- 启动一次 automation,能在 pipeline_run/stage_run/ai_job 表查到完整运行记录
- 杀掉 backend 重启,能从 checkpoint 恢复未完成章节,不重做已完成阶段
- 任何 LLM 调用解析失败,能从 ai_job.output_text 原文回溯

---

## 4. 阶段 1A 详细设计 — 大纲基础闭环

### 4.1 目标

最小可用的大纲闭环:单章大纲能生成、能评分、能赛马、能过门禁、能被 Writer 引用。**不含 Planner(世界观/角色手工维护即可)和伏笔台账(留 1B)**。

### 4.2 OutlinerService(大纲生成)

#### 4.2.1 单章大纲生成流程
```
1. 加载 outline_memory:前序大纲摘要(不含伏笔台账,留 1B)
2. 装配 prompt(世界观+角色+premise+前章摘要)
3. 调 Worker 生成(记录到 ai_job)
4. Spring Boot 解析 JSON + 本地结构校验
5. 写入 novel_outline
```

#### 4.2.2 多候选赛马(outline_race)
- 同一章并发生成 N 个候选(默认 N=3),每个候选独立写 `novel_generation_candidate`
- 每个候选立即调 OutlineReviewerService 评分
- 任一候选达门槛:标记 is_promoted,复制到正式 `novel_outline`,停止其他候选
- 全部失败:取最高分候选的审查反馈,汇总后进入下一轮(最多 3 轮 × 3 次)

### 4.3 OutlineReviewerService(大纲评分)

#### 4.3.1 评分维度
| 维度 | 权重 | 说明 |
|---|---|---|
| 剧情推进 | 高 | 是否有明确推进,无重复 |
| 前后衔接 | 高 | 是否承接前章,为后章铺垫 |
| 独立冲突 | 中 | 本章是否有独立冲突,非过渡章 |
| 结构功能 | 中 | story_beat 是否到位 |
| 可写性 | 中 | 信息量是否足够 writer 落笔 |

**注意**:伏笔设计维度留到 1B(此时还没台账,无法评估伏笔回收)。

#### 4.3.2 本地确定性预检(嵌入 Spring Boot)
调用 LLM 前先跑本地校验,不达标的硬失败(不走 LLM 节省成本):
- `key_events` 为空或少于 3 条
- `summary` 是模板占位词("200字详细摘要""章节标题")
- `characters_involved` 中规范角色名册核对(防称呼漂移)

### 4.4 大纲提前窗口

写第 N 章正文前,确保第 N 到 N+lookahead(默认 10)章大纲都已生成并过审。窗口大小可配。

### 4.5 AutomationService 接入

阶段 1A 的 Automation 改造范围**收窄**:只在现有 writeChapter 前插入"确保本章大纲过审"步骤,不动 commit/review 流程。

```java
for (chapterNo in startNo..endNo) {
    // 阶段 1A 新增:确保本章大纲过审(含赛马)
    outlineService.ensureChapterOutlineApproved(projectId, chapterNo);

    // 复用现有:writeChapter(review/commit 不动)
    writeResponse = aiWritingService.writeChapter(...); // Writer 读取 novel_outline
    ...
}
```

Writer 端改造:从 `novel_outline` 读取本章大纲(替代当前的纯 context_pack 驱动)。

### 4.6 阶段 1A 交付清单

**新建 Java 类**:
- `service/OutlinerService.java` — 大纲生成 + 赛马
- `service/OutlineReviewerService.java` — 大纲评分 + 本地预检
- `service/OutlineRaceService.java` — 多候选赛马调度
- `service/OutlineMemoryService.java` — 前序大纲摘要装配
- `domain/NovelOutline.java`, `NovelGenerationCandidate.java`, `NovelOutlineReview.java`
- 对应 Repository 3 个
- `dto/OutlineDto.java`, `OutlineReviewDto.java`, `CandidateDto.java`

**改造**:
- `AiWritingService`:Writer 优先读 `novel_outline`(回退到 context_pack 兼容旧项目)
- `AutomationService`:插入 ensureChapterOutlineApproved

**新建 Worker 任务**:
- `GENERATE_OUTLINE` — 单章大纲生成
- `REVIEW_OUTLINE` — 大纲评分

**新建 prompts**:
- `app/prompts/outline.py` — 大纲生成 prompt(移植自 Node,去掉伏笔指令)
- `app/prompts/outline_review.py` — 大纲审查 prompt

**前端**:
- `frontend-next/app/outlines/page.tsx` — 大纲管理页(查看/重生成/审查报告/候选对比)
- `frontend-next/lib/api/outlines.ts`

**数据库**:3 张新表(outline/review/candidate)

### 4.7 阶段 1A 验收标准

- 单章大纲能赛马生成,达门槛即发布
- 大纲审查门槛 **8.0**(配置项,阶段 2 升到 8.5)
- 大纲能被 Writer 引用,正文质量比"无大纲直写"有可感知提升
- pipeline_run/stage_run 能记录每个大纲候选的生成+评分
- 跑 5 章连续生成不报错

---

## 5. 阶段 1B 详细设计 — 伏笔闭环

### 5.1 目标

在 1A 大纲闭环基础上,加上伏笔台账 + 伏笔门禁 + 补丁修复,实现 critical_dangling = 0 的硬约束。

### 5.2 ForeshadowingLedgerService(台账读写)

扩展已有的 `ForeshadowingLedgerService.java`(当前只有 dangling 查询,需补全):

```java
class ForeshadowingLedgerService {
    // 读
    Ledger loadLedger(projectId);
    List<Thread> danglingThreads(projectId, asOfChapter);
    List<Thread> dueInWindow(projectId, windowStart, windowEnd);  // 滚动窗口用

    // 写(Outliner 钩子调用)
    String registerThread(ledger, plantedAt, setup, category, priority);
    void resolveThread(ledger, threadId, resolvedAt, resolution);

    // 全量重建(Audit 调用)
    Ledger rebuildFromOutlines(projectId);

    // 计算
    int computeMustResolveBy(plantedAt, totalChapters, category);
}
```

`computeMustResolveBy` 按类别推算:
- character_internal:planted + 总章数 × 40%
- plot_mystery:中点(midpoint)之前
- world_rule:finale 之前(95%)
- power_system:planted + 总章数 × 60%
- relationship:planted + 总章数 × 25%

### 5.3 Outliner 集成台账钩子

OutlinerService 生成大纲后,解析 `foreshadowing_field`:
- `[埋]描述(F00X)` → `registerThread()`
- `[收]F00X 回收说明` → `resolveThread()`

**强约定**(机器可解析):埋设用 `[埋]` 前缀 + 伏笔 id,回收用 `[收]` 前缀 + 伏笔 id。

### 5.4 ForeshadowingAuditService(伏笔闭环门禁)

#### 5.4.1 触发模式(修复原文档的逻辑矛盾)

原文档 §3.4 写"全量大纲完成后、Writer 前硬门禁",但伪代码在最后一章才 audit,逻辑矛盾。**现明确两种模式,通过配置选择**:

**模式 A:全书大纲先行(`full_book_mode`,适合追求质量的整本生成)**
```
Planner
  ↓
生成全书大纲(赛马 + 过审)
  ↓
ForeshadowingAudit 全量对账 ← 硬门禁在此
  ↓
Writer 按章写正文
```
规则:`critical_dangling == 0` 才放行 Writer。

**模式 B:滚动窗口(`rolling_mode`,MVP 默认,适合边写边生成)**
```
确保 N 到 N+lookahead 章大纲过审
  ↓
检查窗口内伏笔风险 ← 门禁在此
  ↓
写第 N 章
  ↓
窗口前移
```
规则:`critical_due_in_window == 0`(只阻断已到期或即将到期的 critical 伏笔,不要求全书)。

**默认 rolling_mode**,配置 `foreshadowing.audit_mode` 切换。两种模式不能混用。

#### 5.4.2 流程(以模式 A 为例)
```
1. rebuild_ledger():扫全书 novel_outline,对账修正台账(不依赖 Outliner 实时写入)
2. compute_dangling():status != resolved AND chapter > must_resolve_by
3. 对每条 dangling,调 Worker 生成"回收补丁"(指定回收章 + 情节)
4. apply_patches():把补丁增量写入对应章 novel_outline 的 key_events/foreshadowing_field
5. 门禁判定:critical_dangling == 0 ? 通过 : 阻断
6. 重跑 1-2 直到通过或达重试上限(默认 3 轮)
```

#### 5.4.3 回收补丁 prompt 核心
```
你是伏笔回收专家。以下伏笔在大纲中埋下但未回收,在指定章节插入回收情节,
不得改动已有主线,只增量补 key_events/foreshadowing_field。

待回收:[{id, setup, category, priority}]
指定回收章:{min(must_resolve_by, total_chapters)}

要求:
1. 自然融入该章已有剧情,不突兀
2. 制造情感/信息回报,不一笔带过
3. 输出 JSON: {thread_id, target_chapter, key_events_addition, foreshadowing_update, resolution_summary}
```

#### 5.4.4 门禁规则
- 模式 A:`critical_dangling > 0` → 阻断 Writer
- 模式 B:`critical_due_in_window > 0` → 阻断 Writer
- `major_dangling > 3`(模式 A)/ `major_due_in_window > 3`(模式 B):阻断
- `minor`:仅警告

### 5.5 AutomationService 接入(1B 增量)

在 1A 基础上插入伏笔门禁:

```java
for (chapterNo in startNo..endNo) {
    outlineService.ensureChapterOutlineApproved(projectId, chapterNo);  // 1A

    // 1B 新增:伏笔门禁
    if (!foreshadowingAuditService.passGate(projectId, chapterNo)) {
        throw new RuntimeException("伏笔门禁未通过,阻断 Writer");
    }

    writeResponse = aiWritingService.writeChapter(...);  // 复用现有
    ...
}
```

Writer 端增强:注入"本章必须回收的伏笔"到 prompt(移植 Node 的 `_ledger_resolve_directive`)。

### 5.6 阶段 1B 交付清单

**新建/扩展 Java 类**:
- `service/ForeshadowingLedgerService.java` — **扩展**(补全登记/回收/重建/due 查询)
- `service/ForeshadowingAuditService.java` — 门禁 + 补丁
- `service/ForeshadowingParserService.java` — `[埋]/[收]` 解析
- `domain/NovelForeshadowingLedger.java`
- `repository/ForeshadowingLedgerRepository.java`

**改造**:
- `OutlinerService`:生成后调 ForeshadowingParserService 更新台账
- `AiWritingService`:Writer prompt 注入本章应回收伏笔
- `AutomationService`:插入伏笔门禁

**新建 Worker 任务**:
- `GENERATE_FORESHADOWING_PATCH` — 伏笔补丁

**新建 prompts**:
- `app/prompts/foreshadowing_patch.py`

**数据库**:`novel_foreshadowing_ledger` 表

### 5.7 阶段 1B 验收标准

- Outliner 生成的大纲能用 `[埋]/[收]` 约定正确更新台账
- Audit 能从全书大纲全量重建台账(不依赖 Outliner 实时写入)
- 模式 A:critical_dangling == 0 才放行 Writer
- 模式 B:窗口内 critical 到期伏笔必须安排回收
- 补丁能正确增量写入大纲,不破坏主线
- 跑 5 章连续生成,伏笔台账与大纲一致

---

## 6. 阶段 1 总验收(1A + 1B 合并后)

- 整本终审分(BookReviewer)**≥ 7.5**,定位为**观察指标非硬门禁**
- 说明:阶段 1 交付的是"结构正确性"(大纲闭环 + 伏笔无悬空),整本终审失分主要转移到正文 AI 味问题,留给阶段 2 解决。阶段 2 完成后整本终审分会到 8.5+。

---

## 7. 阶段 2 详细设计 — 去 AI 化增强

### 7.1 AI 味本地检测器(Java 重写)

#### 7.1.1 移植 Node `ai_flavor_detector.py`

`backend-springboot/.../service/AiFlavorDetector.java`(确定性,不耗 API)。

12 种检测规则:

| 维度 | 规则 | 阈值 |
|---|---|---|
| `parallel_sentiment` | 连续 ≥3 个"不仅…而且…更…" | ≥1处/章 → major |
| `summary_ending` | 章末 300 字内匹配元叙述词:"就这样""故事才刚刚开始""他明白了" | ≥1 → major |
| `adjective_pileup` | 高频 AI 形容词密度:璀璨/磅礴/恐怖/惊天/震撼 | ≥2/千字 → minor |
| `low_variance` | 段落字数方差/均值 < 0.4 | → minor |
| `meta_narration` | "作为""以下是""本章完""字数:" | ≥1 → major |
| `telling_not_showing` | "他感到/他意识到/他明白了/心中涌起" | ≥3/章 → minor |
| `micro_expression_cliche` | "眼中闪过一丝/嘴角微微上扬/心中暗道" | ≥2 → major |
| `soft_adverb_overuse` | "缓缓/微微/默默/淡淡" | ≥4 → minor |
| `simile_overuse` | "仿佛/宛如/如同/犹如" | ≥3 → minor |
| `dash_overuse` | "——" | >4 → minor |
| `essay_connective` | "毫无疑问/众所周知/总而言之/不得不说" | ≥1 → major |
| `sentence_uniformity` | 句长方差过低 | → minor |

#### 7.1.2 输出结构(直接移植 Node,不改主结构)

```json
{
  "ai_flavor_score": 7.2,
  "issues": [
    {
      "type": "summary_ending",
      "severity": "major",
      "location": "章末",
      "evidence": "原句匹配:故事才刚刚开始",
      "suggestion": "章末改成未解决动作或具体威胁"
    }
  ],
  "metrics": {
    "parallel_density": 0.8,
    "paragraph_length_variance": 0.3,
    "penalties": {
      "summary_ending": 1.0,
      "micro_expression_cliche": 0.6
    }
  }
}
```

`ai_flavor_score = 10 - sum(penalties)`。`metrics.penalties` 子字段记录每类扣分,满足可解释性需求(回应审查建议但不改主结构,避免与 Node 不一致带来的回归风险)。

#### 7.1.3 词表可配
`AiFlavorLexicon` 类加载 `ai_flavor_lexicon.json`,支持项目级覆盖(`projects/<id>/ai_flavor_lexicon.json`),适配不同题材。

#### 7.1.4 集成点
- Reviewer 调 LLM 前先跑本地检测,结果作为 `local_analysis.ai_flavor_detection` 注入 prompt
- 若 `ai_flavor_score < ai_flavor_min_score`(配置,默认 7),Reviewer 的 verdict 不得为"通过"
- Writer 重写分支根据检测结果生成针对性去AI化指令

### 7.2 增量编辑(edit ops)

#### 7.2.1 移植 Node `edit_diff.py`

`backend-springboot/.../service/EditDiffService.java`:
- `parseEditOps(rawJson)`:解析 reviewer 输出的 edit ops
- `applyTextEdits(oldText, edits)`:应用 replace/insert/delete
- `similarity(old, new)`:计算全文保留比例
- `checkPreservedRatio`:防止模型违反"局部修改"约定变成全文重写

#### 7.2.2 应用规则
- reviewer 给出 edits → Writer 优先走增量编辑(而非全文重写)
- 全文保留比例 < 0.45 且 edits ≤ 2:疑似全文重写,回退
- 字数不足:回退全文重写
- 增量编辑后跑一次 AI 味复检,若分数下降且原文 ≥ 6.0:回退保留原文

#### 7.2.3 辅助告警指标(轻量统计,不作硬回退)

审查者担心"整体 similarity 还行但关键段落改坏"。经评估:对网络小说几千字章节,全文 similarity 0.45 + edits ≤ 2 的双重约束已能可靠拦截"伪局部修改"(Node 实测整本 8.5 分验证)。但补充以下轻量统计指标写入 `edit_ops_applied`,作辅助告警(触发时记日志,不阻断):

- `changed_paragraph_ratio`:被修改段落占比
- `deleted_paragraph_count`:被删除段落数
- `length_delta_ratio`:字数变化比例

**不做段落级/句子级 diff 对齐**:中文分句、段落边界、对齐算法的工程复杂度远大于收益。若辅助指标告警频繁,再升级。

#### 7.2.4 数据库
- `novel_chapter_version.edit_ops_applied JSONB`(已有微调)
- 记录每轮增量编辑的 ops + 全文保留比例 + 辅助指标 + 复检分数

### 7.3 正文多候选赛马(draft_race)

#### 7.3.1 流程
- 同一章并发 N=3 个 Writer 候选
- 每个候选立即调 Reviewer 评分
- 任一候选达 `draft_pass_score`(配置)+ 本地 AI 味 ≥ `ai_flavor_min_score`:发布到 `novel_chapter_version`,停止其他候选
- 全部失败:取最高分候选的审查反馈,进入下一轮
- 重写优先走增量编辑;增量编辑失败再全文重写

#### 7.3.2 配置
- `draft_race.enabled`(默认 true)
- `draft_race.candidates`(默认 3)
- `draft_race.max_workers`(默认 3)
- `draft_race.stop_on_first_pass`(默认 true)

### 7.4 去AI化专项重写分支

#### 7.4.1 触发条件
Reviewer 的 `scores.ai_flavor < ai_flavor_min_score` 或本地检测 `ai_flavor_score < ai_flavor_min_score`。

#### 7.4.2 专用 prompt(移植 Node `_deai_rewrite_directives`)
根据检测结果生成针对性指令:
- `parallel_sentiment` → 打破排比工整,改长短句交替 + 具体动作
- `summary_ending` → 章末禁总结性收尾,必须未解决问题/突然威胁
- `adjective_pileup` → 删空泛形容词,换具体感官细节
- `micro_expression_cliche` → 删套路微表情,用动作外化情绪
- ... (12 类对应 12 条指令)

### 7.5 门槛配置化(回应审查:不写死 8.5)

```yaml
novel:
  gate:
    outline-pass-score: 8.0      # 阶段 1A;阶段 2 升到 8.5
    draft-pass-score: 8.0        # 阶段 1A;阶段 2 升到 8.5
    book-final-score: 7.5        # 阶段 1 观察指标;阶段 2 升到 8.5
    ai-flavor-min-score: 7.0
    max-outline-rounds: 3
    max-draft-rounds: 3
```

阶段 1A/1B 用 8.0 门槛(调试期现实),阶段 2 提升到 8.5。不同题材/模型差异大,配置化避免硬编码。

### 7.6 阶段 2 交付清单

**新建 Java 类**:
- `service/AiFlavorDetector.java` — 本地确定性检测
- `service/EditDiffService.java` — 增量编辑算法
- `service/DraftRaceService.java` — 正文赛马调度
- `config/AiFlavorLexicon.java` — 词表加载
- `config/NovelGateProperties.java` — 门槛配置
- `resources/ai_flavor_lexicon.json` — 默认词表

**改造**:
- `QualityReviewService`:集成本地检测 + 增量编辑路径
- `AiWritingService`:增加赛马模式 + 去AI化重写分支
- `DeAiReviewService`:复用本地检测预筛

**Worker 任务类型**:
- `REGENERATE_CHAPTER_INCREMENTAL` — 基于增量编辑的重写

**prompts**:
- `app/prompts/revision.py`(已有,增强去AI化指令)

### 7.7 阶段 2 验收标准

- 本地 AI 味检测器对 5 章样本检测,与 Node 输出一致(回归测试,golden case)
- 增量编辑全文保留比例 ≥ 0.6 的章节占 80%+
- 正文赛马至少 1 个候选达 8.5 + AI 味 ≥ 7
- 整本终审分 ≥ 8.5(此时 book-final-score 配置升到 8.5,变为硬门禁)
- 单章平均生成成本不增加超过 30%(本地预筛省下 LLM 调用)

---

## 8. 阶段 3 详细设计 — 稳定运行

### 8.1 auto_batch 看护(Java 重写)

#### 8.1.1 移植 `scripts/auto_batch.py`

`backend-springboot/.../service/BatchWatchdogService.java`:
- 启动批量任务并实时监控
- 检测失败/卡章/异常退出后自动恢复
- 每次重启前清空项目脏数据(可选)
- 限制连续重启次数(默认 3),防止无限循环

#### 8.1.2 卡章检测
- 监控 pipeline_run 进度,STUCK_MINUTES(默认 20)无推进视为卡章
- 卡章触发:重启 Worker + 清理当前章状态 + 重试

#### 8.1.3 错误分类
| error_type | 处理 |
|---|---|
| `timeout` | 重启容器 + 重试(transient) |
| `json_parse` | 增强 prompt 重试 + 记录 |
| `revise_too_short` | 增强 revise 重试逻辑 + 记录 |
| `stuck` | 清理 + 重启 |
| `unknown_failure` | 记录后退出,等人工 |

### 8.2 断点续传增强

#### 8.2.1 现状
阶段 0 已建立 CheckpointService(阶段级断点:planner_done/outline_approved/foreshadowing_audited/draft_done/commit_applied)。阶段 3 在此基础上增强长跑恢复。

#### 8.2.2 增强
- 重启后从最近 checkpoint 恢复,不重做已完成阶段
- 大纲/正文/commit 三个阶段独立可恢复
- 配合 BatchWatchdog:进程异常退出后,重启自动 resume 而非从头开始

### 8.3 企业微信推送

#### 8.3.1 移植 `push_notifier.py`
- `WeChatPushService.java`:统一进度格式
- 推送内容:大纲进度/初稿进度/字数/审查/终稿/活跃进程/预计剩余
- 推送频率可配(默认 120s)
- 单例 lock 防重复推送

#### 8.3.2 配置
- `novel_project.webhook_url`
- 或环境变量 `NOVEL_WEBHOOK_URL`
- 不硬编码到通用代码

### 8.4 watchdog 监控

#### 8.4.1 移植 `gate_watchdog.py`
- `GateWatchdogService.java`:只读监控大纲/正文 lane
- 发现 lane 停止或同章连续无推进 → 推送告警
- 跨进程单例(用 Redis lock)

### 8.5 阶段 3 交付清单

**新建 Java 类**:
- `service/BatchWatchdogService.java` — auto_batch 看护
- `service/WeChatPushService.java` — 企业微信推送
- `service/GateWatchdogService.java` — 质量门监控
- `dto/WeChatPushPayload.java`
- (CheckpointService 在阶段 0 已建,此处增强长跑恢复逻辑)

**改造**:
- `JobRecoveryConfig`:集成 BatchWatchdog,异常退出自动 resume
- `AutomationService`:复用阶段 0 的 checkpoint

**前端**:
- `frontend-next/app/automation/page.tsx`:增加看护配置面板(重启次数/卡章阈值/webhook)
- `frontend-next/lib/api/automation.ts`:增加 watchdog 控制接口

### 8.6 阶段 3 验收标准

- BatchWatchdog 能检测卡章并自动恢复(模拟 timeout 测试)
- 断点续传:杀掉 backend 进程后重启,从最近 checkpoint 恢复
- 企业微信推送格式与 Node 一致,频率可配
- 跑 100 章模拟长跑,无人工干预完成率 ≥ 90%

---

## 9. Node 退役计划

### 9.1 退役触发条件
阶段 0/1A/1B/2/3 全部交付且通过验收后。

### 9.2 退役步骤
1. **算法对齐验证**:每个移植的算法,用相同输入跑 Node 和 Java 版本,输出一致(允许浮点误差)
2. **回归测试**:用 novels14 等价项目在 Java 版本上跑完整本,分数不低于 Node 版本
3. **Node 归档**:`Node/` 移到 `archive/Node-legacy/`,README 标注"已退役,能力迁移至 backend-springboot"
4. **文档更新**:plan 文档标注"实现状态:已完成"

### 9.3 不立即删除的原因
- 留作算法参考和回归对比基线
- 至少保留一个版本周期

---

## 10. 风险与缓解

| 风险 | 缓解 |
|---|---|
| Java 重写算法与 Node 输出不一致 | 每个算法写单元测试,用 Node 真实输出作 golden case |
| 多候选赛马成本翻 3 倍 | 本地预筛省 LLM 调用;stop_on_first_pass;候选数可配 |
| 伏笔台账强约定模型不遵守 | ForeshadowingAudit 全量语义重建台账(不依赖实时写入),实时写入仅辅助 |
| 增量编辑破坏原文 | 保留比例阈值 0.45;AI 味复检回退;edits 数限制 1 条 |
| 长跑卡章 | BatchWatchdog + checkpoint + 卡章检测 |
| Worker 职责越界 | 明确 Worker 只调 LLM,业务逻辑全在 Spring Boot |
| 大纲层增加流程时长 | 大纲阶段独立可缓存;提前窗口并行生成 |

---

## 11. 不做的事(YAGNI)

- **不做** MCP Server:plan 文档提到 MCP,但本次聚焦三件套内部闭环。MCP 文档作为外部 Agent 接入层的设计已完成保留,待三阶段稳定后再接入(避免与"已实现 MCP 文档"冲突 — 当前目标是自动化生产流水线,不是让 Claude Code/OpenClaw 操作系统)
- **不做** pgvector 向量检索增强(现有全文检索够用,向量检索留待 1000 万字优化阶段)
- **不做** 多模型调度(先用单一模型跑通,多模型留待平台化阶段)
- **不做** 复杂知识图谱/读者期待系统/人物关系图谱(plan 文档标注"第二阶段",本次不涉及)
- **不做** Tauri 桌面端/多用户权限/团队协作(plan 文档标注"后期")
- **不做** Node 的媒体生成(封面/视频/主题歌)— 超出本次核心范围
- **不做** 独立的 `novel_prompt_template` 表:prompt 版本管理有价值,但阶段一就上完整 prompt 表+版本控制+灰度切换属于过早优化。**改用**:文件系统管理 prompts(ai-worker 已是 .py 文件),`novel_ai_job.prompt_code + prompt_version`(从文件 hash 推导)保证可追溯。专门的 prompt_template 表留待后续
- **不做** 全量 `novel_state_change_log` 状态变更审计表:全部状态变更都记录会数据爆炸(每章 commit 就有角色/伏笔/任务多个状态变更)。**改用**:commit 应用时写一份变更摘要到 `chapter_commit.commit_json`(现有机制),如后续确实需要审计回滚再单独设计
- **不做** 段落级/句子级 diff 对齐算法:工程复杂度远大于收益,Node 实测整本 8.5 分已验证全文 similarity 0.45 + edits ≤ 2 足够。补充轻量统计指标作辅助告警(见 §7.2.3)

---

## 12. 实施顺序总览

```
阶段 0(运行基础设施) ──┐
  1. 3 张运维表(pipeline_run/stage_run/ai_job)
  2. PipelineRunService
  3. CheckpointService(阶段级断点)
  4. AiJobRecorder(LLM 调用记录)
  5. JobService 改造(Redis 队列 + 持久化审计)
                          │
阶段 1A(大纲基础闭环) ──┤
  1. 3 张表(outline/outline_review/candidate)
  2. OutlinerService + outline_race
  3. OutlineReviewerService + 本地预检
  4. OutlineMemoryService(前序摘要)
  5. Writer 读取大纲写正文
  6. Automation 插入 ensureChapterOutlineApproved
  7. 前端大纲管理页
  8. 联调验收(门槛 8.0)
                          │
阶段 1B(伏笔闭环) ──────┤
  1. novel_foreshadowing_ledger 表
  2. ForeshadowingLedgerService 扩展
  3. [埋]/[收] 解析
  4. ForeshadowingAuditService(模式 A/B)
  5. 伏笔补丁生成 + 应用
  6. Outliner 台账钩子
  7. Writer prompt 注入应回收伏笔
  8. 联调验收
                          │
阶段 2(去 AI 化增强) ──┤
  1. AiFlavorDetector 本地检测(门槛升到 8.5)
  2. EditDiffService 增量编辑
  3. DraftRaceService 正文赛马
  4. 去AI化专项重写分支
  5. QualityReview/AiWriting 集成
  6. 联调验收(整本终审 ≥ 8.5)
                          │
阶段 3(稳定运行) ──────┘
  1. BatchWatchdog 看护
  2. Checkpoint 增强(阶段 0 已有基础)
  3. WeChatPush 推送
  4. GateWatchdog 监控
  5. 前端控制面板
  6. 长跑验收(100/1000 章)
  7. Node 退役
```

每个阶段内部遵循:**数据库 → 服务层 → Worker prompts → 前端 → 联调验收**。
每个阶段交付后,先验证当前阶段效果再进入下一阶段(避免一次性铺开)。

---

## 13. 成功定义

整套系统交付完成后,应能:

1. 从 `premise.txt` 一键启动批量生成,跑通完整 8 阶段流水线
2. 整本终审分稳定 ≥ 8.5(plan 文档核心目标)
3. 整本伏笔无 critical dangling(无烂尾)
4. 1000 章长跑无人工干预完成率 ≥ 90%
5. Node 目录归档,单一系统形态
