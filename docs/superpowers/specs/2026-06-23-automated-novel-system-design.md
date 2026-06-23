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

### 0.4 阶段划分(对应优先级)

| 阶段 | 目标 | 核心交付 | 预期效果 |
|---|---|---|---|
| **阶段一** | 大纲层 + 门禁 | Planner/Outliner/OutlineReviewer/ForeshadowingAudit + 4 张新表 + Automation 改造 | 整本质量 6→8 分 |
| **阶段二** | 去 AI 化增强 | AI 味本地检测(Java) + 增量编辑 + 去AI化专项重写 | 单章 8→8.5+,消除 AI 塑料感 |
| **阶段三** | 稳定运行 | auto_batch 看护 + 断点续传 + 卡章检测 + 企业微信推送 | 支撑 1000 章长跑不停机 |

---

## 1. 总体架构演进

### 1.1 流水线演进对比

**现状(单 Agent 直写)**:
```
writeChapter → quality/deai review → commit extract + apply
```

**演进后(8 阶段 + 3 门禁)**:
```
Planner(世界观/角色)                    ── 契约校验
   ↓
Outliner(逐章大纲,3 候选赛马)
   ↓
OutlineReviewer(大纲评分)               ── 门禁1: 大纲 ≥ 8.5
   ↓
ForeshadowingAudit(伏笔台账对账)        ── 门禁2: critical_dangling = 0
   ↓
Writer(正文,3 候选赛马 + 增量编辑)
   ↓
Reviewer(正文评分,含本地 AI 味预筛)     ── 门禁3: 正文 ≥ 8.5
   ↓
QualityReview + DeAiReview(并行二次审稿)
   ↓
CommitExtractor + ApplyCommit(状态回写)
   ↓
BookReviewer(整本终审,8 维度加权)
```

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

### 2.1 新增 4 张表

#### 2.1.1 `novel_outline`(大纲表)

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

#### 2.1.2 `novel_foreshadowing_ledger`(伏笔台账)

对应 Node 的 `reports/foreshadowing_ledger.json`。

```sql
CREATE TABLE novel_foreshadowing_ledger (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    thread_id VARCHAR(20) NOT NULL,     -- F001, F002 ...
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

## 3. 阶段一详细设计 — 大纲层 + 门禁

### 3.1 Planner Agent(世界观/角色生成)

#### 3.1.1 职责
- 输入:`premise.txt` + 项目配置 + origin/ 参考素材
- 输出:写入 `novel_bible`(世界观/规则/禁忌)+ `novel_character`(主角+配角档案)
- 兼容现有:若 bible/character 已存在则跳过(断点续传)

#### 3.1.2 契约校验门禁
Planner 输出后,Spring Boot 校验:
- protagonist 必须有 name + motivation + speech_style
- 至少 3 个有名配角
- bible 至少包含 world_rule + forbidden_rule
- 校验失败则重试(最多 3 次),仍失败阻断流程

### 3.2 Outliner Agent(逐章大纲生成)

#### 3.2.1 单章大纲生成流程
```
1. 加载 outline_memory:前序大纲摘要 + dangling 伏笔清单
2. 装配 prompt(世界观+角色+premise+前章摘要+本章应回收伏笔)
3. 调 Worker 生成(返回大纲 JSON 文本)
4. Spring Boot 解析 JSON + 结构校验(必填字段非空)
5. 解析 foreshadowing_field:登记新伏笔 / 标记回收伏笔到台账
6. 写入 novel_outline + 增量更新 novel_foreshadowing_ledger
```

#### 3.2.2 多候选赛马(outline_race)
- 同一章并发生成 N 个候选(默认 N=3),每个候选独立写 `novel_generation_candidate`
- 每个候选立即调 OutlineReviewer 评分
- 任一候选达 8.5 分:标记 is_promoted,复制到正式 `novel_outline`,停止其他候选
- 全部失败:取最高分候选的审查反馈,汇总后进入下一轮(最多 3 轮 × 3 次)

#### 3.2.3 大纲提前窗口
写第 N 章正文前,确保第 N 到 N+lookahead(默认 10)章大纲都已生成并过审。窗口大小可配。

### 3.3 OutlineReviewer Agent(大纲评分)

#### 3.3.1 评分维度
| 维度 | 权重 | 说明 |
|---|---|---|
| 剧情推进 | 高 | 是否有明确推进,无重复 |
| 前后衔接 | 高 | 是否承接前章,为后章铺垫 |
| 独立冲突 | 中 | 本章是否有独立冲突,非过渡章 |
| 伏笔设计 | 高 | 是否合理埋设/回收,无悬空 |
| 结构功能 | 中 | story_beat 是否到位 |
| 可写性 | 中 | 信息量是否足够 writer 落笔 |

#### 3.3.2 本地确定性预检(嵌入 Spring Boot)
调用 LLM 前,先跑本地校验,不达标的硬失败(不走 LLM 节省成本):
- `key_events` 为空或少于 3 条
- `summary` 是模板占位词("200字详细摘要""章节标题")
- `foreshadowing_field`/`power_progression` 缺失
- `characters_involved` 中规范角色名册核对(防称呼漂移)

#### 3.3.3 输出契约
```json
{
  "overall_score": 8.5,
  "verdict": "通过|需修改|需重写",
  "strengths": ["唯一优点,80字内"],
  "weaknesses": ["唯一不足,80字内"],
  "suggestions": ["唯一修改建议,80字内"],
  "continuity_issues": ["连续性问题"],
  "edits": [{"type":"replace","old":"...","new":"..."}],
  "local_analysis": {"structure_ok":true, "character_presence":{"absent":[]}}
}
```

### 3.4 ForeshadowingAudit(伏笔闭环门禁)

#### 3.4.1 触发时机
全量大纲生成完成后、Writer 阶段开始前的**硬门禁**。

#### 3.4.2 流程
```
1. rebuild_ledger():扫全书 novel_outline,对账修正台账
2. compute_dangling():status != resolved AND chapter > must_resolve_by
3. 对每条 dangling,调 Worker 生成"回收补丁"(指定回收章 + 情节)
4. apply_patches():把补丁增量写入对应章 novel_outline 的 key_events/foreshadowing_field
5. 门禁判定:critical_dangling == 0 ? 通过 : 阻断
6. 重跑 1-2 直到通过或达重试上限(默认 3 轮)
```

#### 3.4.3 回收补丁 prompt 核心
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

#### 3.4.4 门禁规则
- `critical_dangling > 0`:**阻断 Writer**,要求人工或自动补丁后重审
- `major_dangling > 3`:阻断
- `minor_dangling`:仅警告

### 3.5 AutomationService 改造

将 `runPipeline()` 从单 Agent 流水线改为多阶段编排。保留现有 `AiWritingService`/`QualityReviewService`/`DeAiReviewService`/`CommitExtractorService` 的接口,在内部分阶段调用。

```java
public void runPipeline(jobId, request) {
    // 阶段0:Planner(可跳过)
    if (!skipPlanner) plannerService.runOrVerify(projectId);

    // 阶段1:大纲提前窗口
    outlineService.ensureLookahead(projectId, startNo, endNo, lookahead);

    for (chapterNo in startNo..endNo) {
        if (shouldStop(jobId)) return;

        // 阶段2:确保本章大纲过审(含赛马)
        outlineService.ensureChapterOutlineApproved(projectId, chapterNo);

        // 阶段3:伏笔门禁(全量大纲就绪后只做单章校验)
        if (chapterNo == endNo) foreshadowingAuditService.audit(projectId);

        // 阶段4:写正文(复用现有,阶段二会加赛马+增量编辑)
        writeResponse = aiWritingService.writeChapter(...);

        // 阶段5:质量+去AI化审稿(复用现有)
        if (!skipReviews) { qualityReview; deAiReview; revise; }

        // 阶段6:Commit(复用现有)
        if (!skipCommit) { extractCommit; applyCommit; }

        updateJobProgress(jobId, chapterNo);
    }

    // 阶段7:整本终审(可选)
    bookReviewerService.finalReview(projectId);
}
```

### 3.6 阶段一交付清单

**新建 Java 类**:
- `service/PlannerService.java` — Planner 编排 + 契约校验
- `service/OutlinerService.java` — 大纲生成 + 赛马 + 台账钩子
- `service/OutlineReviewerService.java` — 大纲评分 + 本地预检
- `service/ForeshadowingAuditService.java` — 伏笔闭环门禁 + 补丁
- `service/OutlineRaceService.java` — 多候选赛马调度
- `service/ForeshadowingLedgerService.java` — **扩展**(已有,增补登记/回收/dangling 查询 API)
- `service/BookReviewerService.java` — 整本终审
- `domain/NovelOutline.java`, `NovelForeshadowingLedger.java`, `NovelGenerationCandidate.java`, `NovelOutlineReview.java`
- 对应 Repository 4 个
- `dto/OutlineDto.java`, `OutlineReviewDto.java`, `CandidateDto.java`

**新建 Worker 任务类型**:
- `GENERATE_OUTLINE` — 单章大纲生成
- `REVIEW_OUTLINE` — 大纲评分
- `GENERATE_FORESHADOWING_PATCH` — 伏笔补丁
- `RUN_PLANNER` — 世界观/角色生成
- `BOOK_FINAL_REVIEW` — 整本终审

**新建 prompts**:
- `app/prompts/outline.py` — 大纲生成 prompt(移植自 Node)
- `app/prompts/outline_review.py` — 大纲审查 prompt
- `app/prompts/foreshadowing_patch.py` — 伏笔补丁 prompt
- `app/prompts/planner.py` — 世界观/角色生成 prompt
- `app/prompts/book_review.py` — 整本终审 prompt

**前端**:
- `frontend-next/app/outlines/page.tsx` — 大纲管理页(查看/重生成/审查报告)
- `frontend-next/lib/api/outlines.ts`

**数据库**:
- 4 张新表 + 索引(Flyway migration)

### 3.7 阶段一验收标准

- 能从 `premise.txt` 跑通 Planner → Outliner → OutlineReviewer → ForeshadowingAudit 全链路
- 大纲审查门槛 8.5,多候选赛马至少 1 个达 8.5 即发布
- 伏笔台账能登记/回收,门禁阻断 critical_dangling
- Automation 流水线改造完成,跑 5 章连续生成不报错
- 整本终审分 ≥ 7.5

**说明**:阶段一交付的是"结构正确性"(大纲闭环 + 伏笔无悬空),整本终审的失分主要转移到正文 AI 味问题。阶段二去 AI 化增强后,整本终审分会从 7.5 提升到 8.5+。两个阶段的验收口径互补,不重复。

---

## 4. 阶段二详细设计 — 去 AI 化增强

### 4.1 AI 味本地检测器(Java 重写)

#### 4.1.1 移植 Node `ai_flavor_detector.py`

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

综合 `ai_flavor_score = 10 - 加权扣分`。

#### 4.1.2 词表可配
`AiFlavorLexicon` 类加载 `ai_flavor_lexicon.json`,支持项目级覆盖(`projects/<id>/ai_flavor_lexicon.json`),适配不同题材。

#### 4.1.3 集成点
- Reviewer 调 LLM 前先跑本地检测,结果作为 `local_analysis.ai_flavor_detection` 注入 prompt
- 若 `ai_flavor_score < 7`,Reviewer 的 verdict 不得为"通过"
- Writer 重写分支根据检测结果生成针对性去AI化指令

### 4.2 增量编辑(edit ops)

#### 4.2.1 移植 Node `edit_diff.py`

`backend-springboot/.../service/EditDiffService.java`:
- `parseEditOps(rawJson)`:解析 reviewer 输出的 edit ops
- `applyTextEdits(oldText, edits)`:应用 replace/insert/delete
- `similarity(old, new)`:计算保留比例
- `checkPreservedRatio`:防止模型违反"局部修改"约定变成全文重写

#### 4.2.2 应用规则
- reviewer 给出 edits → Writer 优先走增量编辑(而非全文重写)
- 保留比例 < 0.45 且 edits ≤ 2:疑似全文重写,回退
- 字数不足:回退全文重写
- 增量编辑后跑一次 AI 味复检,若分数下降且原文 ≥ 6.0:回退保留原文

### 4.2.3 数据库
- `novel_chapter_version.edit_ops_applied JSONB`(已有微调)
- 记录每轮增量编辑的 ops + 保留比例 + 复检分数

### 4.3 正文多候选赛马(draft_race)

#### 4.3.1 流程
- 同一章并发 N=3 个 Writer 候选
- 每个候选立即调 Reviewer 评分
- 任一候选达 8.5 + 本地 AI 味 ≥ 7:发布到 `novel_chapter_version`,停止其他候选
- 全部失败:取最高分候选的审查反馈,进入下一轮
- 重写优先走增量编辑;增量编辑失败再全文重写

#### 4.3.2 配置
- `draft_race.enabled`(默认 true)
- `draft_race.candidates`(默认 3)
- `draft_race.max_workers`(默认 3)
- `draft_race.stop_on_first_pass`(默认 true)

### 4.4 去AI化专项重写分支

#### 4.4.1 触发条件
Reviewer 的 `scores.ai_flavor < 7` 或本地检测 `ai_flavor_score < 7`。

#### 4.4.2 专用 prompt(移植 Node `_deai_rewrite_directives`)
根据检测结果生成针对性指令:
- `parallel_sentiment` → 打破排比工整,改长短句交替 + 具体动作
- `summary_ending` → 章末禁总结性收尾,必须未解决问题/突然威胁
- `adjective_pileup` → 删空泛形容词,换具体感官细节
- `micro_expression_cliche` → 删套路微表情,用动作外化情绪
- ... (12 类对应 12 条指令)

### 4.5 阶段二交付清单

**新建 Java 类**:
- `service/AiFlavorDetector.java` — 本地确定性检测
- `service/EditDiffService.java` — 增量编辑算法
- `service/DraftRaceService.java` — 正文赛马调度
- `config/AiFlavorLexicon.java` — 词表加载
- `resources/ai_flavor_lexicon.json` — 默认词表

**改造**:
- `QualityReviewService`:集成本地检测 + 增量编辑路径
- `AiWritingService`:增加赛马模式 + 去AI化重写分支
- `DeAiReviewService`:复用本地检测预筛

**Worker 任务类型**:
- `REGENERATE_CHAPTER_INCREMENTAL` — 基于增量编辑的重写

**prompts**:
- `app/prompts/revision.py`(已有,增强去AI化指令)

### 4.6 阶段二验收标准

- 本地 AI 味检测器对 5 章样本检测,与 Node 输出一致(回归测试)
- 增量编辑保留比例 ≥ 0.6 的章节占 80%+
- 正文赛马至少 1 个候选达 8.5 + AI 味 ≥ 7
- 整本终审分 ≥ 8.5
- 单章平均生成成本不增加超过 30%(本地预筛省下 LLM 调用)

---

## 5. 阶段三详细设计 — 稳定运行

### 5.1 auto_batch 看护(Java 重写)

#### 5.1.1 移植 `scripts/auto_batch.py`

`backend-springboot/.../service/BatchWatchdogService.java`:
- 启动批量任务并实时监控
- 检测失败/卡章/异常退出后自动恢复
- 每次重启前清空项目脏数据(可选)
- 限制连续重启次数(默认 3),防止无限循环

#### 5.1.2 卡章检测
- 监控 job 进度,STUCK_MINUTES(默认 20)无推进视为卡章
- 卡章触发:重启 Worker + 清理当前章状态 + 重试

#### 5.1.3 错误分类
| error_type | 处理 |
|---|---|
| `timeout` | 重启容器 + 重试(transient) |
| `json_parse` | 增强 prompt 重试 + 记录 |
| `revise_too_short` | 增强 revise 重试逻辑 + 记录 |
| `stuck` | 清理 + 重启 |
| `unknown_failure` | 记录后退出,等人工 |

### 5.2 断点续传增强

#### 5.2.1 现状
已有 `JobRecoveryConfig.java`(应用启动时恢复未完成 job)。

#### 5.2.2 增强
- 每个 stage 完成后写检查点到 `novel_task.task_stage`
- 重启后从最近检查点恢复,不重做已完成阶段
- 大纲/正文/commit 三个阶段独立可恢复

### 5.3 企业微信推送

#### 5.3.1 移植 `push_notifier.py`
- `WeChatPushService.java`:统一进度格式
- 推送内容:大纲进度/初稿进度/字数/审查/终稿/活跃进程/预计剩余
- 推送频率可配(默认 120s)
- 单例 lock 防重复推送

#### 5.3.2 配置
- `novel_project.webhook_url`
- 或环境变量 `NOVEL_WEBHOOK_URL`
- 不硬编码到通用代码

### 5.4 watchdog 监控

#### 5.4.1 移植 `gate_watchdog.py`
- `GateWatchdogService.java`:只读监控大纲/正文 lane
- 发现 lane 停止或同章连续无推进 → 推送告警
- 跨进程单例(用 Redis lock)

### 5.5 阶段三交付清单

**新建 Java 类**:
- `service/BatchWatchdogService.java` — auto_batch 看护
- `service/WeChatPushService.java` — 企业微信推送
- `service/GateWatchdogService.java` — 质量门监控
- `service/CheckpointService.java` — 断点续传检查点
- `dto/WeChatPushPayload.java`

**改造**:
- `JobRecoveryConfig`:集成 checkpoint
- `AutomationService`:每个 stage 写 checkpoint

**前端**:
- `frontend-next/app/automation/page.tsx`:增加看护配置面板(重启次数/卡章阈值/webhook)
- `frontend-next/lib/api/automation.ts`:增加 watchdog 控制接口

### 5.6 阶段三验收标准

- BatchWatchdog 能检测卡章并自动恢复(模拟 timeout 测试)
- 断点续传:杀掉 backend 进程后重启,从最近 checkpoint 恢复
- 企业微信推送格式与 Node 一致,频率可配
- 跑 100 章模拟长跑,无人工干预完成率 ≥ 90%

---

## 6. Node 退役计划

### 6.1 退役触发条件
阶段一/二/三全部交付且通过验收后。

### 6.2 退役步骤
1. **算法对齐验证**:每个移植的算法,用相同输入跑 Node 和 Java 版本,输出一致(允许浮点误差)
2. **回归测试**:用 novels14 等价项目在 Java 版本上跑完整本,分数不低于 Node 版本
3. **Node 归档**:`Node/` 移到 `archive/Node-legacy/`,README 标注"已退役,能力迁移至 backend-springboot"
4. **文档更新**:plan 文档标注"实现状态:已完成"

### 6.3 不立即删除的原因
- 留作算法参考和回归对比基线
- 至少保留一个版本周期

---

## 7. 风险与缓解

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

## 8. 不做的事(YAGNI)

- **不做** MCP Server(plan 文档提到,但本次聚焦三件套内部闭环,MCP 留待未来 Agent 集成阶段)
- **不做** pgvector 向量检索增强(现有全文检索够用,向量检索留待 1000 万字优化阶段)
- **不做** 多模型调度(先用单一模型跑通,多模型留待平台化阶段)
- **不做** 复杂知识图谱/读者期待系统/人物关系图谱(plan 文档标注"第二阶段",本次不涉及)
- **不做** Tauri 桌面端/多用户权限/团队协作(plan 文档标注"后期")
- **不做** Node 的媒体生成(封面/视频/主题歌)— 超出本次核心范围

---

## 9. 实施顺序总览

```
阶段一(大纲层 + 门禁) ──┐
  1. 数据库 4 张新表 + migration
  2. Planner + 契约校验
  3. Outliner + 赛马 + 台账钩子
  4. OutlineReviewer + 本地预检
  5. ForeshadowingAudit 门禁
  6. AutomationService 改造
  7. BookReviewer 整本终审
  8. 前端大纲管理页
  9. 联调验收
                          │
阶段二(去 AI 化增强) ────┤
  1. AiFlavorDetector 本地检测
  2. EditDiffService 增量编辑
  3. DraftRaceService 正文赛马
  4. 去AI化专项重写分支
  5. QualityReview/AiWriting 集成
  6. 联调验收
                          │
阶段三(稳定运行) ────────┘
  1. BatchWatchdog 看护
  2. Checkpoint 断点续传
  3. WeChatPush 推送
  4. GateWatchdog 监控
  5. 前端控制面板
  6. 长跑验收
  7. Node 退役
```

每个阶段内部遵循:**数据库 → 服务层 → Worker prompts → 前端 → 联调验收**。
每个阶段交付后,先验证当前阶段效果再进入下一阶段(避免一次性铺开)。

---

## 10. 成功定义

整套系统交付完成后,应能:

1. 从 `premise.txt` 一键启动批量生成,跑通完整 8 阶段流水线
2. 整本终审分稳定 ≥ 8.5(plan 文档核心目标)
3. 整本伏笔无 critical dangling(无烂尾)
4. 1000 章长跑无人工干预完成率 ≥ 90%
5. Node 目录归档,单一系统形态
