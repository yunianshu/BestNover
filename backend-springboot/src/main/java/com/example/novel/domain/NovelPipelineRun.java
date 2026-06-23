package com.example.novel.domain;

import com.example.novel.enums.PipelineRunStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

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

    @JdbcTypeCode(SqlTypes.JSON)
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
