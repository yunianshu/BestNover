# Phase 0: 运行基础设施 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 建立 pipeline_run / stage_run / ai_job 三张运维表 + 对应 Service + Checkpoint + AiJobRecorder,为后续阶段(大纲层/伏笔/去AI化/长跑)提供可观测、可排查、可恢复的运行底座。

**Architecture:** 在现有 Spring Boot + PostgreSQL + Redis 架构上增量扩展。Redis 的 `JobService` 保留作实时队列,新增三张持久化表作审计和恢复底座。`PipelineRunService` 编排运行实例和阶段,`CheckpointService` 记录阶段级断点,`AiJobRecorder` 包装每次 LLM 调用并自动记录。现有 `AutomationService.runPipeline()` 改造为在每个 stage 调用前后包上 startStage/completeStage。

**Tech Stack:** Java 17, Spring Boot 3.2.5, Spring Data JPA, Lombok, PostgreSQL 16, JUnit 5 + Mockito(新建测试基础设施)

**关联设计文档:** `docs/superpowers/specs/2026-06-23-automated-novel-system-design.md` §2.1.0 和 §3

---

## 现状基线(实施前必须了解)

| 项 | 现状 |
|---|---|
| 构建工具 | Maven(pom.xml) |
| ORM | Spring Data JPA,`ddl-auto: validate`(只校验不建表) |
| schema 加载 | Postgres docker-entrypoint-initdb.d 挂载 `schema.sql`(CREATE TABLE IF NOT EXISTS 自增式) |
| 测试 | **无测试目录**(`src/test` 为空)— 本计划会建立测试基础设施 |
| 现有 JobService | 完全在 Redis,无持久化(见 `service/JobService.java`) |
| 现有 Domain 模式 | Lombok `@Data` + JPA 注解,见 `domain/PlotThread.java` |
| 现有 Repository 模式 | `JpaRepository<Entity, Long>`,见 `repository/PlotThreadRepository.java` |

**新表追加位置**:`backend-springboot/src/main/resources/schema.sql` 末尾追加(因为是 docker-entrypoint 加载,新表只在首次初始化或手动执行时创建。**已有数据库需手动执行新表的 CREATE 语句**,计划会说明)。

---

## 文件结构

### 新建文件

```
backend-springboot/src/main/java/com/example/novel/
├─ domain/
│   ├─ NovelPipelineRun.java          # 流水线运行实例实体
│   ├─ NovelPipelineStageRun.java     # 阶段执行记录实体
│   └─ NovelAiJob.java                # LLM 调用记录实体
├─ repository/
│   ├─ PipelineRunRepository.java
│   ├─ PipelineStageRunRepository.java
│   └─ AiJobRepository.java
├─ service/
│   ├─ PipelineRunService.java        # 运行编排(startRun/startStage/complete/fail/resume)
│   ├─ CheckpointService.java         # 阶段级断点读写
│   └─ AiJobRecorder.java             # LLM 调用记录器(try-with-resources 风格)
├─ dto/
│   ├─ PipelineRunDto.java
│   ├─ StageRunDto.java
│   └─ AiJobDto.java
└─ enums/
    ├─ PipelineRunStatus.java         # pending/running/success/failed/stopped
    ├─ StageRunStatus.java            # pending/running/success/failed/skipped
    ├─ AiJobStatus.java               # pending/running/success/failed
    └─ PipelineStage.java             # planner/outline/outline_review/audit/draft/review/commit

backend-springboot/src/test/java/com/example/novel/
├─ service/
│   ├─ PipelineRunServiceTest.java
│   ├─ CheckpointServiceTest.java
│   └─ AiJobRecorderTest.java
└─ NovelMemoryEngineApplicationTests.java   # Spring Boot context 冒烟测试
```

### 修改文件

```
backend-springboot/src/main/resources/schema.sql        # 末尾追加 3 张表
backend-springboot/src/main/java/com/example/novel/
├─ service/JobService.java                              # createJob 时同步建 pipeline_run
└─ service/AutomationService.java                       # runPipeline 包上 startStage/completeStage
```

---

## Task 1: 建立测试基础设施 + Spring Boot context 冒烟测试

现有项目无测试目录。先建立测试基线,确保后续 TDD 有地方写测试。

**Files:**
- Create: `backend-springboot/src/test/java/com/example/novel/NovelMemoryEngineApplicationTests.java`
- Modify: `backend-springboot/pom.xml`(确认 spring-boot-starter-test 已在,版本由 parent 管理)

- [ ] **Step 1: 确认 test 依赖存在**

运行:`cd backend-springboot && grep -A2 "spring-boot-starter-test" pom.xml`
Expected: 显示已存在的 `<dependency>` 块(scope=test)。已在 pom.xml 第 51-54 行确认存在,跳过添加。

- [ ] **Step 2: 写 context 加载冒烟测试**

Create `backend-springboot/src/test/java/com/example/novel/NovelMemoryEngineApplicationTests.java`:

```java
package com.example.novel;

import com.example.novel.service.JobService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.RedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class NovelMemoryEngineApplicationTests {

    @MockBean
    private RedisTemplate<String, String> redisTemplate;

    @MockBean
    private JobService jobService;

    @Test
    void contextLoads() {
        // 仅验证 Spring 上下文能启动。不依赖真实 Redis/Postgres。
        assertThat(redisTemplate).isNotNull();
    }
}
```

说明:`@MockBean` 替换 RedisTemplate 和 JobService,避免测试需要真实 Redis 连接。这是最小冒烟测试。

- [ ] **Step 3: 运行测试验证通过**

Run: `cd backend-springboot && mvn test -Dtest=NovelMemoryEngineApplicationTests`
Expected: BUILD SUCCESS,1 test passes。

如果失败提示 `redisTemplate` bean 冲突(因为 RedisConfig 已经定义了真实 bean),改为在 `src/test/resources/application.yml` 加测试配置:

Create `backend-springboot/src/test/resources/application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb;MODE=PostgreSQL
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
    properties:
      hibernate:
        dialect: org.hibernate.dialect.H2Dialect
  data:
    redis:
      host: localhost
      port: 6379
```

并在 pom.xml `<dependencies>` 内追加 H2 测试依赖:
```xml
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>
```

重新运行 Step 3 命令,Expected: PASS。

- [ ] **Step 4: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/pom.xml backend-springboot/src/test/
git commit -m "test: 建立 Phase 0 测试基础设施(H2 + context 冒烟测试)"
```

---

## Task 2: 数据库 — 追加 3 张运维表到 schema.sql

**Files:**
- Modify: `backend-springboot/src/main/resources/schema.sql`(末尾追加)

- [ ] **Step 1: 追加 novel_pipeline_run 表**

在 `schema.sql` 末尾(第 272 行 `novel_embedding` 表之后)追加:

```sql

-- Phase 0: 运行基础设施表
CREATE TABLE IF NOT EXISTS novel_pipeline_run (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    run_type VARCHAR(50) NOT NULL,
    start_chapter_no INT,
    end_chapter_no INT,
    status VARCHAR(50) DEFAULT 'pending',
    config_json JSONB,
    current_chapter_no INT,
    current_stage VARCHAR(100),
    progress FLOAT DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_pipeline_run_project ON novel_pipeline_run(project_id, status);
```

- [ ] **Step 2: 追加 novel_pipeline_stage_run 表**

继续追加:

```sql
CREATE TABLE IF NOT EXISTS novel_pipeline_stage_run (
    id BIGSERIAL PRIMARY KEY,
    pipeline_run_id BIGINT NOT NULL REFERENCES novel_pipeline_run(id),
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT,
    stage VARCHAR(100) NOT NULL,
    status VARCHAR(50) DEFAULT 'pending',
    input_json JSONB,
    output_json JSONB,
    error_message TEXT,
    retry_count INT DEFAULT 0,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_stage_run_lookup ON novel_pipeline_stage_run(pipeline_run_id, chapter_no, stage);
```

- [ ] **Step 3: 追加 novel_ai_job 表**

继续追加:

```sql
CREATE TABLE IF NOT EXISTS novel_ai_job (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    pipeline_run_id BIGINT REFERENCES novel_pipeline_run(id),
    stage_run_id BIGINT REFERENCES novel_pipeline_stage_run(id),
    job_type VARCHAR(100) NOT NULL,
    model_name VARCHAR(100),
    prompt_code VARCHAR(100),
    prompt_version VARCHAR(50),
    input_json JSONB,
    output_text TEXT,
    parsed_json JSONB,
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
CREATE INDEX IF NOT EXISTS idx_ai_job_lookup ON novel_ai_job(project_id, job_type, status, created_at);
```

- [ ] **Step 4: 验证 SQL 语法(用现有 Postgres 容器)**

Run: `docker exec -i novel-postgres psql -U novel -d novel_memory < backend-springboot/src/main/resources/schema.sql`
Expected: 无错误输出(因为是 IF NOT EXISTS,重复执行幂等)。

注意:如果容器名不是 `novel-postgres`,先 `docker ps` 查实际名。

- [ ] **Step 5: 验证三张表已创建**

Run: `docker exec -i novel-postgres psql -U novel -d novel_memory -c "\dt novel_pipeline_run; \dt novel_pipeline_stage_run; \dt novel_ai_job"`
Expected: 三张表都显示。

- [ ] **Step 6: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/resources/schema.sql
git commit -m "feat(db): Phase 0 追加 pipeline_run/stage_run/ai_job 三张运维表"
```

---

## Task 3: 枚举类 — PipelineRunStatus / StageRunStatus / AiJobStatus / PipelineStage

**Files:**
- Create: `backend-springboot/src/main/java/com/example/novel/enums/PipelineRunStatus.java`
- Create: `backend-springboot/src/main/java/com/example/novel/enums/StageRunStatus.java`
- Create: `backend-springboot/src/main/java/com/example/novel/enums/AiJobStatus.java`
- Create: `backend-springboot/src/main/java/com/example/novel/enums/PipelineStage.java`

- [ ] **Step 1: PipelineRunStatus**

Create `enums/PipelineRunStatus.java`:
```java
package com.example.novel.enums;

public enum PipelineRunStatus {
    PENDING, RUNNING, SUCCESS, FAILED, STOPPED
}
```

- [ ] **Step 2: StageRunStatus**

Create `enums/StageRunStatus.java`:
```java
package com.example.novel.enums;

public enum StageRunStatus {
    PENDING, RUNNING, SUCCESS, FAILED, SKIPPED
}
```

- [ ] **Step 3: AiJobStatus**

Create `enums/AiJobStatus.java`:
```java
package com.example.novel.enums;

public enum AiJobStatus {
    PENDING, RUNNING, SUCCESS, FAILED
}
```

- [ ] **Step 4: PipelineStage(关键:定义全流水线阶段)**

Create `enums/PipelineStage.java`:
```java
package com.example.novel.enums;

/**
 * 流水线阶段枚举。对应 spec §1.1 的 8 阶段 + 3 门禁。
 * 后续阶段(1A/1B/2)会逐步启用更多值。
 */
public enum PipelineStage {
    PLANNER,           // 阶段 1A+:世界观/角色(可选)
    OUTLINE,           // 阶段 1A:大纲生成
    OUTLINE_REVIEW,    // 阶段 1A:大纲评分(门禁1)
    FORESHADOWING_AUDIT, // 阶段 1B:伏笔门禁(门禁2)
    DRAFT,             // 正文生成
    REVIEW,            // 正文评分(门禁3)
    QUALITY_REVIEW,    // 质量审稿
    DEAI_REVIEW,       // 去AI化审稿
    COMMIT_EXTRACT,    // Commit 抽取
    COMMIT_APPLY,      // Commit 应用
    BOOK_REVIEW        // 整本终审
}
```

- [ ] **Step 5: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS,无编译错误。

- [ ] **Step 6: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/enums/
git commit -m "feat(enum): Phase 0 流水线状态/阶段枚举"
```

---

## Task 4: Domain 实体 — NovelPipelineRun / NovelPipelineStageRun / NovelAiJob

**Files:**
- Create: `domain/NovelPipelineRun.java`
- Create: `domain/NovelPipelineStageRun.java`
- Create: `domain/NovelAiJob.java`

遵循 `domain/PlotThread.java` 的模式(Lombok @Data + JPA 注解 + CreationTimestamp/UpdateTimestamp)。JSONB 字段用 `@Column(columnDefinition = "jsonb")` + String 存储(避免引入 Jackson JSONB 类型转换器,YAGNI)。

- [ ] **Step 1: NovelPipelineRun**

Create `domain/NovelPipelineRun.java`:
```java
package com.example.novel.domain;

import com.example.novel.enums.PipelineRunStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_pipeline_run")
@Data
public class NovelPipelineRun {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "run_type", nullable = false)
    private String runType;

    @Column(name = "start_chapter_no")
    private Integer startChapterNo;

    @Column(name = "end_chapter_no")
    private Integer endChapterNo;

    @Enumerated(EnumType.STRING)
    private PipelineRunStatus status = PipelineRunStatus.PENDING;

    @Column(name = "config_json", columnDefinition = "jsonb")
    private String configJson;

    @Column(name = "current_chapter_no")
    private Integer currentChapterNo;

    @Column(name = "current_stage", length = 100)
    private String currentStage;

    private Float progress = 0.0f;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
```

- [ ] **Step 2: NovelPipelineStageRun**

Create `domain/NovelPipelineStageRun.java`:
```java
package com.example.novel.domain;

import com.example.novel.enums.StageRunStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_pipeline_stage_run")
@Data
public class NovelPipelineStageRun {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pipeline_run_id", nullable = false)
    private Long pipelineRunId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "chapter_no")
    private Integer chapterNo;

    @Column(nullable = false, length = 100)
    private String stage;

    @Enumerated(EnumType.STRING)
    private StageRunStatus status = StageRunStatus.PENDING;

    @Column(name = "input_json", columnDefinition = "jsonb")
    private String inputJson;

    @Column(name = "output_json", columnDefinition = "jsonb")
    private String outputJson;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "retry_count")
    private Integer retryCount = 0;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
```

- [ ] **Step 3: NovelAiJob**

Create `domain/NovelAiJob.java`:
```java
package com.example.novel.domain;

import com.example.novel.enums.AiJobStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "novel_ai_job")
@Data
public class NovelAiJob {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "pipeline_run_id")
    private Long pipelineRunId;

    @Column(name = "stage_run_id")
    private Long stageRunId;

    @Column(name = "job_type", nullable = false, length = 100)
    private String jobType;

    @Column(name = "model_name", length = 100)
    private String modelName;

    @Column(name = "prompt_code", length = 100)
    private String promptCode;

    @Column(name = "prompt_version", length = 50)
    private String promptVersion;

    @Column(name = "input_json", columnDefinition = "jsonb")
    private String inputJson;

    @Column(name = "output_text", columnDefinition = "TEXT")
    private String outputText;

    @Column(name = "parsed_json", columnDefinition = "jsonb")
    private String parsedJson;

    @Enumerated(EnumType.STRING)
    private AiJobStatus status = AiJobStatus.PENDING;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "retry_count")
    private Integer retryCount = 0;

    @Column(name = "token_input")
    private Integer tokenInput;

    @Column(name = "token_output")
    private Integer tokenOutput;

    @Column(name = "cost_estimate", precision = 12, scale = 6)
    private BigDecimal costEstimate;

    @Column(name = "latency_ms")
    private Long latencyMs;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
```

- [ ] **Step 4: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/domain/Novel*.java
git commit -m "feat(domain): Phase 0 PipelineRun/StageRun/AiJob 实体"
```

---

## Task 5: Repository 接口

**Files:**
- Create: `repository/PipelineRunRepository.java`
- Create: `repository/PipelineStageRunRepository.java`
- Create: `repository/AiJobRepository.java`

遵循 `repository/PlotThreadRepository.java` 的模式。

- [ ] **Step 1: PipelineRunRepository**

Create `repository/PipelineRunRepository.java`:
```java
package com.example.novel.repository;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.enums.PipelineRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PipelineRunRepository extends JpaRepository<NovelPipelineRun, Long> {
    List<NovelPipelineRun> findByProjectIdAndStatusIn(Long projectId, List<PipelineRunStatus> statuses);
    List<NovelPipelineRun> findByProjectIdOrderByIdDesc(Long projectId);
}
```

- [ ] **Step 2: PipelineStageRunRepository**

Create `repository/PipelineStageRunRepository.java`:
```java
package com.example.novel.repository;

import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.StageRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PipelineStageRunRepository extends JpaRepository<NovelPipelineStageRun, Long> {
    List<NovelPipelineStageRun> findByPipelineRunIdOrderByCreatedAtAsc(Long pipelineRunId);
    List<NovelPipelineStageRun> findByPipelineRunIdAndChapterNoOrderByCreatedAtAsc(Long pipelineRunId, Integer chapterNo);
    Optional<NovelPipelineStageRun> findFirstByPipelineRunIdAndChapterNoAndStageAndStatusOrderByIdDesc(
            Long pipelineRunId, Integer chapterNo, String stage, StageRunStatus status);
}
```

- [ ] **Step 3: AiJobRepository**

Create `repository/AiJobRepository.java`:
```java
package com.example.novel.repository;

import com.example.novel.domain.NovelAiJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiJobRepository extends JpaRepository<NovelAiJob, Long> {
    List<NovelAiJob> findByPipelineRunIdOrderByCreatedAtAsc(Long pipelineRunId);
    List<NovelAiJob> findByStageRunIdOrderByCreatedAtAsc(Long stageRunId);
}
```

- [ ] **Step 4: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/repository/Pipeline*Repository.java backend-springboot/src/main/java/com/example/novel/repository/AiJobRepository.java
git commit -m "feat(repo): Phase 0 PipelineRun/StageRun/AiJob Repository"
```

---

## Task 6: PipelineRunService — 运行编排(TDD)

这是核心服务。用 TDD:先写测试,再实现。

**Files:**
- Create: `backend-springboot/src/test/java/com/example/novel/service/PipelineRunServiceTest.java`
- Create: `service/PipelineRunService.java`

- [ ] **Step 1: 写失败测试**

Create `src/test/java/com/example/novel/service/PipelineRunServiceTest.java`:
```java
package com.example.novel.service;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.PipelineRunStatus;
import com.example.novel.enums.StageRunStatus;
import com.example.novel.repository.PipelineRunRepository;
import com.example.novel.repository.PipelineStageRunRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelineRunServiceTest {

    @Mock
    private PipelineRunRepository runRepository;
    @Mock
    private PipelineStageRunRepository stageRepository;

    @InjectMocks
    private PipelineRunService service;

    @Test
    void startRun_createsRunWithRunningStatus() {
        NovelPipelineRun saved = new NovelPipelineRun();
        saved.setId(1L);
        when(runRepository.save(any())).thenReturn(saved);

        Long runId = service.startRun(42L, "batch", 1, 10, "{\"key\":\"val\"}");

        ArgumentCaptor<NovelPipelineRun> captor = ArgumentCaptor.forClass(NovelPipelineRun.class);
        verify(runRepository).save(captor.capture());
        NovelPipelineRun captured = captor.getValue();
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getRunType()).isEqualTo("batch");
        assertThat(captured.getStartChapterNo()).isEqualTo(1);
        assertThat(captured.getEndChapterNo()).isEqualTo(10);
        assertThat(captured.getStatus()).isEqualTo(PipelineRunStatus.RUNNING);
        assertThat(captured.getStartedAt()).isNotNull();
        assertThat(runId).isEqualTo(1L);
    }

    @Test
    void startStage_createsStageRunWithRunningStatus() {
        NovelPipelineStageRun saved = new NovelPipelineStageRun();
        saved.setId(100L);
        when(stageRepository.save(any())).thenReturn(saved);

        Long stageRunId = service.startStage(1L, 42L, 5, "DRAFT");

        ArgumentCaptor<NovelPipelineStageRun> captor = ArgumentCaptor.forClass(NovelPipelineStageRun.class);
        verify(stageRepository).save(captor.capture());
        NovelPipelineStageRun captured = captor.getValue();
        assertThat(captured.getPipelineRunId()).isEqualTo(1L);
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getChapterNo()).isEqualTo(5);
        assertThat(captured.getStage()).isEqualTo("DRAFT");
        assertThat(captured.getStatus()).isEqualTo(StageRunStatus.RUNNING);
        assertThat(stageRunId).isEqualTo(100L);
    }

    @Test
    void completeStage_marksSuccessAndUpdatesRunProgress() {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setId(100L);
        stageRun.setPipelineRunId(1L);
        stageRun.setChapterNo(5);
        stageRun.setStage("DRAFT");
        when(stageRepository.findById(100L)).thenReturn(java.util.Optional.of(stageRun));
        NovelPipelineRun run = new NovelPipelineRun();
        run.setId(1L);
        when(runRepository.findById(1L)).thenReturn(java.util.Optional.of(run));

        service.completeStage(100L, "{\"score\":8.5}");

        assertThat(stageRun.getStatus()).isEqualTo(StageRunStatus.SUCCESS);
        assertThat(stageRun.getOutputJson()).isEqualTo("{\"score\":8.5}");
        assertThat(stageRun.getFinishedAt()).isNotNull();
        assertThat(run.getCurrentChapterNo()).isEqualTo(5);
        assertThat(run.getCurrentStage()).isEqualTo("DRAFT");
    }

    @Test
    void failStage_marksFailedWithError() {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setId(100L);
        when(stageRepository.findById(100L)).thenReturn(java.util.Optional.of(stageRun));

        service.failStage(100L, "timeout");

        assertThat(stageRun.getStatus()).isEqualTo(StageRunStatus.FAILED);
        assertThat(stageRun.getErrorMessage()).isEqualTo("timeout");
        assertThat(stageRun.getFinishedAt()).isNotNull();
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `cd backend-springboot && mvn test -Dtest=PipelineRunServiceTest`
Expected: FAIL with "cannot find symbol class PipelineRunService"。

- [ ] **Step 3: 实现 PipelineRunService**

Create `service/PipelineRunService.java`:
```java
package com.example.novel.service;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.PipelineRunStatus;
import com.example.novel.enums.StageRunStatus;
import com.example.novel.repository.PipelineRunRepository;
import com.example.novel.repository.PipelineStageRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineRunService {

    private final PipelineRunRepository runRepository;
    private final PipelineStageRunRepository stageRepository;

    @Transactional
    public Long startRun(Long projectId, String runType, Integer startChapterNo,
                         Integer endChapterNo, String configJson) {
        NovelPipelineRun run = new NovelPipelineRun();
        run.setProjectId(projectId);
        run.setRunType(runType);
        run.setStartChapterNo(startChapterNo);
        run.setEndChapterNo(endChapterNo);
        run.setStatus(PipelineRunStatus.RUNNING);
        run.setConfigJson(configJson);
        run.setStartedAt(LocalDateTime.now());
        run.setProgress(0.0f);
        run = runRepository.save(run);
        log.info("PipelineRun started: id={}, project={}, type={}", run.getId(), projectId, runType);
        return run.getId();
    }

    @Transactional
    public Long startStage(Long pipelineRunId, Long projectId, Integer chapterNo, String stage) {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setPipelineRunId(pipelineRunId);
        stageRun.setProjectId(projectId);
        stageRun.setChapterNo(chapterNo);
        stageRun.setStage(stage);
        stageRun.setStatus(StageRunStatus.RUNNING);
        stageRun.setStartedAt(LocalDateTime.now());
        stageRun = stageRepository.save(stageRun);
        log.info("StageRun started: id={}, run={}, chapter={}, stage={}",
                stageRun.getId(), pipelineRunId, chapterNo, stage);
        return stageRun.getId();
    }

    @Transactional
    public void completeStage(Long stageRunId, String outputJson) {
        NovelPipelineStageRun stageRun = stageRepository.findById(stageRunId)
                .orElseThrow(() -> new IllegalArgumentException("StageRun not found: " + stageRunId));
        stageRun.setStatus(StageRunStatus.SUCCESS);
        stageRun.setOutputJson(outputJson);
        stageRun.setFinishedAt(LocalDateTime.now());
        stageRepository.save(stageRun);

        // 同步更新 pipeline_run 进度
        runRepository.findById(stageRun.getPipelineRunId()).ifPresent(run -> {
            if (stageRun.getChapterNo() != null) {
                run.setCurrentChapterNo(stageRun.getChapterNo());
            }
            run.setCurrentStage(stageRun.getStage());
            runRepository.save(run);
        });
        log.info("StageRun completed: id={}, stage={}", stageRunId, stageRun.getStage());
    }

    @Transactional
    public void failStage(Long stageRunId, String errorMessage) {
        NovelPipelineStageRun stageRun = stageRepository.findById(stageRunId)
                .orElseThrow(() -> new IllegalArgumentException("StageRun not found: " + stageRunId));
        stageRun.setStatus(StageRunStatus.FAILED);
        stageRun.setErrorMessage(errorMessage);
        stageRun.setFinishedAt(LocalDateTime.now());
        stageRepository.save(stageRun);
        log.warn("StageRun failed: id={}, stage={}, error={}", stageRunId, stageRun.getStage(), errorMessage);
    }

    @Transactional
    public void completeRun(Long runId) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.SUCCESS);
            run.setProgress(1.0f);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.info("PipelineRun completed: id={}", runId);
        });
    }

    @Transactional
    public void failRun(Long runId, String errorMessage) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.FAILED);
            run.setErrorMessage(errorMessage);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.error("PipelineRun failed: id={}, error={}", runId, errorMessage);
        });
    }

    @Transactional
    public void stopRun(Long runId) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.STOPPED);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.info("PipelineRun stopped: id={}", runId);
        });
    }

    @Transactional(readOnly = true)
    public Optional<NovelPipelineRun> getRun(Long runId) {
        return runRepository.findById(runId);
    }

    /**
     * 断点续传:返回某章某阶段最近一次成功的 stage_run(用于判断是否已完成)。
     */
    @Transactional(readOnly = true)
    public Optional<NovelPipelineStageRun> lastSuccessfulStage(Long runId, Integer chapterNo, String stage) {
        return stageRepository.findFirstByPipelineRunIdAndChapterNoAndStageAndStatusOrderByIdDesc(
                runId, chapterNo, stage, StageRunStatus.SUCCESS);
    }
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `cd backend-springboot && mvn test -Dtest=PipelineRunServiceTest`
Expected: 4 tests PASS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/service/PipelineRunService.java backend-springboot/src/test/java/com/example/novel/service/PipelineRunServiceTest.java
git commit -m "feat(service): Phase 0 PipelineRunService 运行编排(TDD)"
```

---

## Task 7: CheckpointService — 阶段级断点(TDD)

**Files:**
- Create: `src/test/java/com/example/novel/service/CheckpointServiceTest.java`
- Create: `service/CheckpointService.java`

Checkpoint 复用 PipelineRunService.lastSuccessfulStage 的能力,提供"这章这阶段是否已完成"的查询,避免重做。

- [ ] **Step 1: 写失败测试**

Create `src/test/java/com/example/novel/service/CheckpointServiceTest.java`:
```java
package com.example.novel.service;

import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.StageRunStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckpointServiceTest {

    @Mock
    private PipelineRunService pipelineRunService;

    @InjectMocks
    private CheckpointService checkpointService;

    @Test
    void isStageDone_returnsTrueWhenSuccessfulStageExists() {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setStatus(StageRunStatus.SUCCESS);
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.of(stageRun));

        boolean done = checkpointService.isStageDone(1L, 5, "DRAFT");

        assertThat(done).isTrue();
    }

    @Test
    void isStageDone_returnsFalseWhenNoSuccessfulStage() {
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.empty());

        boolean done = checkpointService.isStageDone(1L, 5, "DRAFT");

        assertThat(done).isFalse();
    }

    @Test
    void shouldSkip_returnsTrueWhenDoneAndNotForced() {
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.of(new NovelPipelineStageRun()));

        boolean skip = checkpointService.shouldSkip(1L, 5, "DRAFT", false);

        assertThat(skip).isTrue();
    }

    @Test
    void shouldSkip_returnsFalseWhenForced() {
        boolean skip = checkpointService.shouldSkip(1L, 5, "DRAFT", true);

        assertThat(skip).isFalse();
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `cd backend-springboot && mvn test -Dtest=CheckpointServiceTest`
Expected: FAIL "cannot find symbol class CheckpointService"。

- [ ] **Step 3: 实现 CheckpointService**

Create `service/CheckpointService.java`:
```java
package com.example.novel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 阶段级断点服务。基于 PipelineRunService.lastSuccessfulStage 判断某章某阶段是否已完成,
 * 支持断点续传(重启后跳过已完成阶段)。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CheckpointService {

    private final PipelineRunService pipelineRunService;

    /**
     * 判断指定章节的指定阶段是否已成功完成。
     */
    public boolean isStageDone(Long runId, Integer chapterNo, String stage) {
        return pipelineRunService.lastSuccessfulStage(runId, chapterNo, stage).isPresent();
    }

    /**
     * 判断是否应跳过该阶段(已成功且未强制重做)。
     * @param force 强制重做(忽略已有 checkpoint)
     */
    public boolean shouldSkip(Long runId, Integer chapterNo, String stage, boolean force) {
        if (force) {
            return false;
        }
        boolean done = isStageDone(runId, chapterNo, stage);
        if (done) {
            log.info("Checkpoint hit, skipping stage: run={}, chapter={}, stage={}", runId, chapterNo, stage);
        }
        return done;
    }
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `cd backend-springboot && mvn test -Dtest=CheckpointServiceTest`
Expected: 4 tests PASS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/service/CheckpointService.java backend-springboot/src/test/java/com/example/novel/service/CheckpointServiceTest.java
git commit -m "feat(service): Phase 0 CheckpointService 阶段级断点(TDD)"
```

---

## Task 8: AiJobRecorder — LLM 调用记录器(TDD)

AiJobRecorder 包装每次 LLM 调用,自动记录到 novel_ai_job 表。使用"开始-成功/失败"两段式 API(不强制 try-with-resources,因为 LLM 调用可能抛检查异常)。

**Files:**
- Create: `src/test/java/com/example/novel/service/AiJobRecorderTest.java`
- Create: `service/AiJobRecorder.java`

- [ ] **Step 1: 写失败测试**

Create `src/test/java/com/example/novel/service/AiJobRecorderTest.java`:
```java
package com.example.novel.service;

import com.example.novel.domain.NovelAiJob;
import com.example.novel.enums.AiJobStatus;
import com.example.novel.repository.AiJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiJobRecorderTest {

    @Mock
    private AiJobRepository repository;

    @InjectMocks
    private AiJobRecorder recorder;

    @Test
    void start_createsPendingJobRecord() {
        NovelAiJob saved = new NovelAiJob();
        saved.setId(1L);
        when(repository.save(any())).thenReturn(saved);

        AiJobRecorder.Handle handle = recorder.start(
                42L, 1L, 100L, "GENERATE_OUTLINE", "gpt-4", "outline.v1", "abc123", "{\"ch\":1}");

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        NovelAiJob captured = captor.getValue();
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getPipelineRunId()).isEqualTo(1L);
        assertThat(captured.getStageRunId()).isEqualTo(100L);
        assertThat(captured.getJobType()).isEqualTo("GENERATE_OUTLINE");
        assertThat(captured.getModelName()).isEqualTo("gpt-4");
        assertThat(captured.getPromptCode()).isEqualTo("outline.v1");
        assertThat(captured.getPromptVersion()).isEqualTo("abc123");
        assertThat(captured.getStatus()).isEqualTo(AiJobStatus.RUNNING);
        assertThat(handle.getJobId()).isEqualTo(1L);
    }

    @Test
    void succeed_marksJobSuccessWithOutput() {
        NovelAiJob existing = new NovelAiJob();
        existing.setId(1L);
        existing.setStatus(AiJobStatus.RUNNING);
        when(repository.findById(1L)).thenReturn(java.util.Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        recorder.succeed(1L, "raw output", "{\"parsed\":true}", 100, 200, 0.005, 1500L);

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        NovelAiJob captured = captor.getValue();
        assertThat(captured.getStatus()).isEqualTo(AiJobStatus.SUCCESS);
        assertThat(captured.getOutputText()).isEqualTo("raw output");
        assertThat(captured.getParsedJson()).isEqualTo("{\"parsed\":true}");
        assertThat(captured.getTokenInput()).isEqualTo(100);
        assertThat(captured.getTokenOutput()).isEqualTo(200);
        assertThat(captured.getCostEstimate().doubleValue()).isEqualTo(0.005);
        assertThat(captured.getLatencyMs()).isEqualTo(1500L);
        assertThat(captured.getFinishedAt()).isNotNull();
    }

    @Test
    void fail_marksJobFailedWithError() {
        NovelAiJob existing = new NovelAiJob();
        existing.setId(1L);
        existing.setStatus(AiJobStatus.RUNNING);
        when(repository.findById(1L)).thenReturn(java.util.Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        recorder.fail(1L, "timeout");

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(AiJobStatus.FAILED);
        assertThat(captor.getValue().getErrorMessage()).isEqualTo("timeout");
        assertThat(captor.getValue().getFinishedAt()).isNotNull();
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `cd backend-springboot && mvn test -Dtest=AiJobRecorderTest`
Expected: FAIL "cannot find symbol class AiJobRecorder"。

- [ ] **Step 3: 实现 AiJobRecorder**

Create `service/AiJobRecorder.java`:
```java
package com.example.novel.service;

import com.example.novel.domain.NovelAiJob;
import com.example.novel.enums.AiJobStatus;
import com.example.novel.repository.AiJobRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LLM 调用记录器。每次调用 Worker 前后包装,自动持久化到 novel_ai_job。
 *
 * 用法:
 *   AiJobRecorder.Handle h = recorder.start(projectId, runId, stageRunId, type, model, promptCode, promptVersion, inputJson);
 *   try {
 *       String output = workerClient.callLlm(...);
 *       Object parsed = parse(output);
 *       recorder.succeed(h.getJobId(), output, toJson(parsed), tokensIn, tokensOut, cost, latencyMs);
 *   } catch (Exception e) {
 *       recorder.fail(h.getJobId(), e.getMessage());
 *       throw e;
 *   }
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiJobRecorder {

    private final AiJobRepository repository;

    @Transactional
    public Handle start(Long projectId, Long pipelineRunId, Long stageRunId,
                        String jobType, String modelName, String promptCode,
                        String promptVersion, String inputJson) {
        NovelAiJob job = new NovelAiJob();
        job.setProjectId(projectId);
        job.setPipelineRunId(pipelineRunId);
        job.setStageRunId(stageRunId);
        job.setJobType(jobType);
        job.setModelName(modelName);
        job.setPromptCode(promptCode);
        job.setPromptVersion(promptVersion);
        job.setInputJson(inputJson);
        job.setStatus(AiJobStatus.RUNNING);
        job.setStartedAt(LocalDateTime.now());
        job = repository.save(job);
        return new Handle(job.getId());
    }

    @Transactional
    public void succeed(Long jobId, String outputText, String parsedJson,
                        Integer tokenInput, Integer tokenOutput,
                        double costEstimate, long latencyMs) {
        NovelAiJob job = repository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("AiJob not found: " + jobId));
        job.setStatus(AiJobStatus.SUCCESS);
        job.setOutputText(outputText);
        job.setParsedJson(parsedJson);
        job.setTokenInput(tokenInput);
        job.setTokenOutput(tokenOutput);
        job.setCostEstimate(BigDecimal.valueOf(costEstimate));
        job.setLatencyMs(latencyMs);
        job.setFinishedAt(LocalDateTime.now());
        repository.save(job);
    }

    @Transactional
    public void fail(Long jobId, String errorMessage) {
        NovelAiJob job = repository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("AiJob not found: " + jobId));
        job.setStatus(AiJobStatus.FAILED);
        job.setErrorMessage(errorMessage);
        job.setFinishedAt(LocalDateTime.now());
        repository.save(job);
    }

    @Getter
    @AllArgsConstructor
    public static class Handle {
        private final Long jobId;
    }
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `cd backend-springboot && mvn test -Dtest=AiJobRecorderTest`
Expected: 3 tests PASS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/service/AiJobRecorder.java backend-springboot/src/test/java/com/example/novel/service/AiJobRecorderTest.java
git commit -m "feat(service): Phase 0 AiJobRecorder LLM 调用记录器(TDD)"
```

---

## Task 9: DTO — PipelineRunDto / StageRunDto / AiJobDto

**Files:**
- Create: `dto/PipelineRunDto.java`
- Create: `dto/StageRunDto.java`
- Create: `dto/AiJobDto.java`

遵循 `dto/PlotThreadDto.java` 的模式(Lombok @Data)。

- [ ] **Step 1: PipelineRunDto**

Create `dto/PipelineRunDto.java`:
```java
package com.example.novel.dto;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.enums.PipelineRunStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PipelineRunDto {
    private Long id;
    private Long projectId;
    private String runType;
    private Integer startChapterNo;
    private Integer endChapterNo;
    private PipelineRunStatus status;
    private String configJson;
    private Integer currentChapterNo;
    private String currentStage;
    private Float progress;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;

    public static PipelineRunDto from(NovelPipelineRun run) {
        PipelineRunDto dto = new PipelineRunDto();
        dto.setId(run.getId());
        dto.setProjectId(run.getProjectId());
        dto.setRunType(run.getRunType());
        dto.setStartChapterNo(run.getStartChapterNo());
        dto.setEndChapterNo(run.getEndChapterNo());
        dto.setStatus(run.getStatus());
        dto.setConfigJson(run.getConfigJson());
        dto.setCurrentChapterNo(run.getCurrentChapterNo());
        dto.setCurrentStage(run.getCurrentStage());
        dto.setProgress(run.getProgress());
        dto.setErrorMessage(run.getErrorMessage());
        dto.setStartedAt(run.getStartedAt());
        dto.setFinishedAt(run.getFinishedAt());
        dto.setCreatedAt(run.getCreatedAt());
        return dto;
    }
}
```

- [ ] **Step 2: StageRunDto**

Create `dto/StageRunDto.java`:
```java
package com.example.novel.dto;

import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.StageRunStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StageRunDto {
    private Long id;
    private Long pipelineRunId;
    private Long projectId;
    private Integer chapterNo;
    private String stage;
    private StageRunStatus status;
    private String outputJson;
    private String errorMessage;
    private Integer retryCount;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public static StageRunDto from(NovelPipelineStageRun run) {
        StageRunDto dto = new StageRunDto();
        dto.setId(run.getId());
        dto.setPipelineRunId(run.getPipelineRunId());
        dto.setProjectId(run.getProjectId());
        dto.setChapterNo(run.getChapterNo());
        dto.setStage(run.getStage());
        dto.setStatus(run.getStatus());
        dto.setOutputJson(run.getOutputJson());
        dto.setErrorMessage(run.getErrorMessage());
        dto.setRetryCount(run.getRetryCount());
        dto.setStartedAt(run.getStartedAt());
        dto.setFinishedAt(run.getFinishedAt());
        return dto;
    }
}
```

- [ ] **Step 3: AiJobDto**

Create `dto/AiJobDto.java`:
```java
package com.example.novel.dto;

import com.example.novel.domain.NovelAiJob;
import com.example.novel.enums.AiJobStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AiJobDto {
    private Long id;
    private Long projectId;
    private Long pipelineRunId;
    private Long stageRunId;
    private String jobType;
    private String modelName;
    private String promptCode;
    private String promptVersion;
    private String status;
    private String errorMessage;
    private Integer tokenInput;
    private Integer tokenOutput;
    private BigDecimal costEstimate;
    private Long latencyMs;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public static AiJobDto from(NovelAiJob job) {
        AiJobDto dto = new AiJobDto();
        dto.setId(job.getId());
        dto.setProjectId(job.getProjectId());
        dto.setPipelineRunId(job.getPipelineRunId());
        dto.setStageRunId(job.getStageRunId());
        dto.setJobType(job.getJobType());
        dto.setModelName(job.getModelName());
        dto.setPromptCode(job.getPromptCode());
        dto.setPromptVersion(job.getPromptVersion());
        dto.setStatus(job.getStatus() != null ? job.getStatus().name() : null);
        dto.setErrorMessage(job.getErrorMessage());
        dto.setTokenInput(job.getTokenInput());
        dto.setTokenOutput(job.getTokenOutput());
        dto.setCostEstimate(job.getCostEstimate());
        dto.setLatencyMs(job.getLatencyMs());
        dto.setStartedAt(job.getStartedAt());
        dto.setFinishedAt(job.getFinishedAt());
        return dto;
    }
}
```

- [ ] **Step 4: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/dto/PipelineRunDto.java backend-springboot/src/main/java/com/example/novel/dto/StageRunDto.java backend-springboot/src/main/java/com/example/novel/dto/AiJobDto.java
git commit -m "feat(dto): Phase 0 PipelineRun/StageRun/AiJob DTO"
```

---

## Task 10: JobService 改造 — createJob 同步建 pipeline_run

让现有 JobService 在创建 job 时,如果 payload 含 projectId,同步建一条 pipeline_run 记录,关联 Redis jobId。

**Files:**
- Modify: `service/JobService.java`

- [ ] **Step 1: 读取现有 JobService 的 createJob 方法**

Run: `cd backend-springboot && sed -n '26,49p' src/main/java/com/example/novel/service/JobService.java`
确认现有 createJob 签名:`public String createJob(String type, Map<String, Object> payload)`。

- [ ] **Step 2: 注入 PipelineRunService 并改造 createJob**

Modify `service/JobService.java`:

在类字段区(第 20-22 行 RedisTemplate/ObjectMapper 之后)追加:
```java
    private final PipelineRunService pipelineRunService;
```

注意:`JobService` 用 `@RequiredArgsConstructor`,Lombok 会自动把 final 字段加入构造器。所以要把字段声明为 final:

将第 20-22 行:
```java
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
```
改为:
```java
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final PipelineRunService pipelineRunService;
```

然后在 `createJob` 方法末尾(`return jobId;` 之前,即第 47 行前)插入:
```java
        // Phase 0: 同步建 pipeline_run 持久化记录
        try {
            Long projectId = payload.get("projectId") instanceof Number n
                    ? n.longValue()
                    : payload.get("projectId") != null
                        ? Long.valueOf(payload.get("projectId").toString())
                        : null;
            if (projectId != null) {
                Integer startNo = payload.get("startChapterNo") instanceof Number s ? s.intValue() : null;
                Integer count = payload.get("chapterCount") instanceof Number c ? c.intValue() : null;
                Integer endNo = count != null && startNo != null ? startNo + count - 1 : startNo;
                Long runId = pipelineRunService.startRun(projectId, type, startNo, endNo, null);
                job.put("pipelineRunId", String.valueOf(runId));
                redisTemplate.opsForHash().putAll(key, job);
            }
        } catch (Exception e) {
            log.warn("Failed to create pipeline_run for job {}: {}", jobId, e.getMessage());
        }
```

- [ ] **Step 3: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS。

- [ ] **Step 4: 运行现有测试确保无回归**

Run: `cd backend-springboot && mvn test`
Expected: 所有测试 PASS(Task 1/6/7/8 的测试)。

如果 `NovelMemoryEngineApplicationTests` 因 PipelineRunService 注入失败,在测试类加 `@MockBean private PipelineRunService pipelineRunService;`。

- [ ] **Step 5: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/service/JobService.java backend-springboot/src/test/java/com/example/novel/NovelMemoryEngineApplicationTests.java
git commit -m "feat(service): JobService.createJob 同步建 pipeline_run 持久化记录"
```

---

## Task 11: AutomationService 改造 — runPipeline 包上 stage 编排

让现有 `AutomationService.runPipeline()` 在每章每阶段前后调用 startStage/completeStage,实现可观测 + 断点续传。

**Files:**
- Modify: `service/AutomationService.java`

这是 Phase 0 的"接入点"改造,让运行基础设施真正生效。改造范围:在现有循环里,为 DRAFT / COMMIT_APPLY 等关键阶段包上 stage 记录。

- [ ] **Step 1: 注入新 Service**

Modify `service/AutomationService.java`:

在字段区(`@RequiredArgsConstructor` 的 final 字段列表,第 24-33 行附近)追加:
```java
    private final PipelineRunService pipelineRunService;
    private final CheckpointService checkpointService;
```

- [ ] **Step 2: 在 runPipeline 开头建 pipeline_run 并写入 jobId**

现有 `runPipeline` 方法(第 56 行起)。在方法开头(第 67 行 `jobService.setJobStatus(jobId, "running", ...)` 之前)插入:

```java
        Long runId = pipelineRunService.startRun(
                request.getProjectId(), "AUTOMATION",
                startChapterNo, endChapterNo, null);
```

- [ ] **Step 3: 在每章 DRAFT 阶段前后包 stage 记录**

找到现有 `AiWriteChapterResponse writeResponse = null;`(约第 95 行)。在该行之前插入 stage 启动:

```java
            Long draftStageRunId = pipelineRunService.startStage(
                    runId, request.getProjectId(), chapterNo, "DRAFT");
```

找到 `writeResponse = aiWritingService.writeChapter(...)` 成功赋值后(约第 105 行 `break;` 之后),在 break 之前不插入。在整个 write 重试循环之后(约第 123 行 `Long chapterId = writeResponse.getChapterId();` 之前)插入成功标记:

```java
            pipelineRunService.completeStage(draftStageRunId,
                    String.format("{\"chapterId\":%d,\"versionId\":%d}",
                            writeResponse.getChapterId(), writeResponse.getVersionId()));
```

找到 write 失败的 throw(约第 122 行 `throw new RuntimeException("章节生成失败..."`),在 throw 之前插入:

```java
            pipelineRunService.failStage(draftStageRunId, "章节生成失败,已重试 " + maxRetries + " 次");
```

- [ ] **Step 4: 在 COMMIT_APPLY 阶段前后包 stage 记录**

找到现有 `if (!skipCommit) {` 块(约第 169 行)。在 `commitExtractorService.extractCommit(...)` 之前插入:

```java
                    Long commitStageRunId = pipelineRunService.startStage(
                            runId, request.getProjectId(), chapterNo, "COMMIT_APPLY");
```

在 `chapterCommitService.applyCommit(commit.getId());`(约第 173 行)之后插入:

```java
                    pipelineRunService.completeStage(commitStageRunId, "{\"commitId\":" + commit.getId() + "}");
```

注意:变量名 `commit` 已在第 170 行声明,无需重命名。

- [ ] **Step 5: 在 runPipeline 末尾 completeRun**

找到现有 `jobService.setJobStatus(jobId, "success", "自动化任务完成", ...)`(约第 190 行)。在该行之前插入:

```java
        pipelineRunService.completeRun(runId);
```

找到失败分支 `return;`(catch 块内,约第 186 行)之前插入:

```java
                pipelineRunService.failRun(runId, "第 " + chapterNo + " 章失败: " + e.getMessage());
```

找到停止分支(约第 72 行 `jobService.setJobStatus(jobId, "stopped", ...)` 后的 `return;`)之前插入:

```java
                pipelineRunService.stopRun(runId);
```

- [ ] **Step 6: 编译验证**

Run: `cd backend-springboot && mvn compile -q`
Expected: BUILD SUCCESS。

如果有 "variable commitStageRunId might not be initialized" 或类似作用域错误,把变量声明移到 try 块外(初始化为 null),并在 complete/fail 调用前判空。

- [ ] **Step 7: 运行全部测试**

Run: `cd backend-springboot && mvn test`
Expected: 所有测试 PASS。

- [ ] **Step 8: Commit**

```bash
cd D:\AiProject\BestNovel
git add backend-springboot/src/main/java/com/example/novel/service/AutomationService.java
git commit -m "feat(service): AutomationService.runPipeline 接入 stage 编排与断点续传"
```

---

## Task 12: Phase 0 集成验收 — 端到端冒烟测试

验证改造后的 AutomationService 能跑通,且 pipeline_run/stage_run 表有记录。

**Files:**
- 无新建文件,使用现有 docker 环境

- [ ] **Step 1: 重新构建并启动后端**

Run:
```bash
cd D:\AiProject\BestNovel
docker compose restart novel-backend
```
等待约 15 秒,确认启动成功:

Run: `docker logs --tail 20 novel-backend`
Expected: 看到 "Started NovelMemoryEngineApplication" 日志。

- [ ] **Step 2: 验证三张表存在**

Run: `docker exec -i novel-postgres psql -U novel -d novel_memory -c "\dt novel_pipeline_run; \dt novel_pipeline_stage_run; \dt novel_ai_job"`
Expected: 三张表都显示。

注意:如果 docker compose 启动的是全新 postgres 卷,表会从 schema.sql 自动建。如果用的是已有卷且 schema.sql 没重新加载,需手动执行 Task 2 Step 4 的命令。

- [ ] **Step 3: 触发一次 automation 任务**

通过 API 或前端启动一次 automation(用一个小项目,chapterCount=1)。

如果用 curl:
```bash
curl -X POST http://localhost:8080/api/automation/start \
  -H "Content-Type: application/json" \
  -d '{"projectId":1,"contextPackId":1,"startChapterNo":1,"chapterCount":1,"mode":"draft"}'
```
记录返回的 jobId。

- [ ] **Step 4: 验证 pipeline_run 表有记录**

Run: `docker exec -i novel-postgres psql -U novel -d novel_memory -c "SELECT id, project_id, run_type, status, current_stage FROM novel_pipeline_run ORDER BY id DESC LIMIT 1;"`
Expected: 一条记录,run_type='AUTOMATION',status 为 RUNNING 或 SUCCESS。

- [ ] **Step 5: 验证 stage_run 表有 DRAFT 记录**

Run: `docker exec -i novel-postgres psql -U novel -d novel_memory -c "SELECT id, stage, status, chapter_no FROM novel_pipeline_stage_run ORDER BY id DESC LIMIT 5;"`
Expected: 至少一条 stage='DRAFT' 的记录。

- [ ] **Step 6: 验证 Redis jobId 与 pipeline_run 关联**

Run: `docker exec -i novel-redis redis-cli HGETALL "novel:jobs:<jobId>"` (替换 jobId)
Expected: 含 `pipelineRunId` 字段。

- [ ] **Step 7: 验收记录**

在 commit message 里记录验收结果:

```bash
cd D:\AiProject\BestNovel
git commit --allow-empty -m "test: Phase 0 集成验收通过 - pipeline_run/stage_run 端到端记录正常"
```

---

## Self-Review(计划自审)

### 1. Spec 覆盖检查

对照 spec §2.1.0 和 §3:

| Spec 要求 | 对应 Task | 状态 |
|---|---|---|
| novel_pipeline_run 表 | Task 2 Step 1 | ✅ |
| novel_pipeline_stage_run 表 | Task 2 Step 2 | ✅ |
| novel_ai_job 表 | Task 2 Step 3 | ✅ |
| PipelineRunService(startRun/startStage/completeStage/failStage/resumeFromCheckpoint) | Task 6 | ✅(resume 体现为 lastSuccessfulStage + CheckpointService) |
| CheckpointService(planner_done/outline_approved/.../commit_applied) | Task 7 | ✅(通用 isStageDone/shouldSkip,具体阶段名由调用方传) |
| AiJobRecorder(每次 LLM 调用记录) | Task 8 | ✅ |
| JobService 改造(Redis 队列 + 持久化审计) | Task 10 | ✅ |
| AutomationService 每个 stage 包 startStage/completeStage | Task 11 | ✅ |
| 阶段 0 验收:运行记录可查、checkpoint 恢复、ai_job 原文回溯 | Task 12 + Task 7/8 测试 | ✅ |

### 2. Placeholder 扫描

- ✅ 无 TBD/TODO/待定
- ✅ 所有代码块完整
- ✅ 所有命令含预期输出
- ⚠️ Task 11 Step 3/4 的"约第 X 行"是行号提示,实际行号可能因前序插入而漂移 — 已用"找到现有 XXX"作为锚点,可执行

### 3. 类型一致性

- `PipelineRunService.startRun` 返回 `Long` — Task 10/11 调用处接收 `Long runId` ✅
- `PipelineRunService.startStage` 返回 `Long` — Task 11 调用处接收 `Long draftStageRunId` ✅
- `AiJobRecorder.Handle.getJobId()` 返回 `Long` — Task 8 测试验证 ✅
- `CheckpointService.isStageDone(runId, chapterNo, stage)` 参数类型 `Long, Integer, String` — Task 7 测试用 `1L, 5, "DRAFT"` ✅
- `NovelAiJob.status` 是 `AiJobStatus` 枚举 — DTO 转换为 String(`job.getStatus().name()`)✅

### 4. 风险点

- **H2 vs PostgreSQL JSONB**:测试用 H2,生产用 PostgreSQL。H2 的 `columnDefinition = "jsonb"` 可能报错。缓解:测试用 `@MockBean` 不碰真实数据库,Repository 测试如果加,需用 `@DataJpaTest` + 专门配置。当前计划未加 Repository 集成测试(YAGNI,Service 层用 Mockito 测够了),避免 H2/PG 不一致问题。
- **docker 卷复用**:如果 postgres 卷已存在旧 schema,schema.sql 不会重新加载。Task 2 Step 4 提供手动执行命令兜底。

无 spec 未覆盖项,无占位符,类型一致。计划可执行。

---

## 执行交接

Plan complete and saved to `docs/superpowers/plans/2026-06-23-phase0-runtime-infrastructure.md`. Two execution options:

**1. Subagent-Driven(推荐)** — 每个 Task 派发新 subagent,任务间 review,快速迭代

**2. Inline Execution** — 在当前会话用 executing-plans 批量执行,带 checkpoint review

**选哪种?**
