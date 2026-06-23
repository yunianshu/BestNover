package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * 大纲审查报告。对应 Node 的 chapters/outline_review/*.json。
 * 每次 OutlineReviewerService 评分产生一条,记录 round/candidate/verdict/edits。
 */
@Entity
@Table(name = "novel_outline_review")
@Data
public class NovelOutlineReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "outline_id")
    private Long outlineId;

    @Column(name = "chapter_no", nullable = false)
    private Integer chapterNo;

    @Column(name = "round_no")
    private Integer roundNo = 1;

    @Column(name = "candidate_no")
    private Integer candidateNo = 1;

    @Column(name = "overall_score")
    private Float overallScore;

    private String verdict;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String strengths;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String weaknesses;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String suggestions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "continuity_issues", columnDefinition = "jsonb")
    private String continuityIssues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String edits;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "local_analysis", columnDefinition = "jsonb")
    private String localAnalysis;

    private String status = "completed";

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
