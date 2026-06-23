package com.example.novel.domain;

import com.example.novel.enums.AiJobStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_json", columnDefinition = "jsonb")
    private String inputJson;

    @Column(name = "output_text", columnDefinition = "TEXT")
    private String outputText;

    @JdbcTypeCode(SqlTypes.JSON)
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
