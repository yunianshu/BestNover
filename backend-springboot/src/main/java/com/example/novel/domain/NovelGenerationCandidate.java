package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * 候选赛马记录。对应 Node 的 logs/outline_candidates/ 和 logs/draft_candidates/。
 * 每个候选(content+score)记一条,is_promoted=true 表示被采纳为正式产物。
 */
@Entity
@Table(name = "novel_generation_candidate")
@Data
public class NovelGenerationCandidate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "chapter_no", nullable = false)
    private Integer chapterNo;

    @Column(nullable = false, length = 20)
    private String stage;

    @Column(name = "round_no")
    private Integer roundNo = 1;

    @Column(name = "attempt_no")
    private Integer attemptNo = 1;

    @Column(name = "candidate_no")
    private Integer candidateNo = 1;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "review_score")
    private Float reviewScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "review_json", columnDefinition = "jsonb")
    private String reviewJson;

    @Column(name = "is_promoted")
    private Boolean isPromoted = false;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
