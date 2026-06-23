package com.example.novel.domain;

import com.example.novel.enums.OutlineStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * 大纲(逐章)。对应 Node 的 chapters/outline/chapter_XXXX.json。
 * 由 OutlinerService 生成,经 OutlineReviewerService 审查,status=FINAL 后被 Writer 引用。
 */
@Entity
@Table(name = "novel_outline")
@Data
public class NovelOutline {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "chapter_no", nullable = false)
    private Integer chapterNo;

    @Column(name = "version_no")
    private Integer versionNo = 1;

    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "key_events", nullable = false, columnDefinition = "jsonb")
    private String keyEvents;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "characters_involved", columnDefinition = "jsonb")
    private String charactersInvolved;

    @Column(name = "location")
    private String location;

    private String mood;

    @Column(name = "chapter_hook", columnDefinition = "TEXT")
    private String chapterHook;

    @Column(name = "foreshadowing_field", columnDefinition = "TEXT")
    private String foreshadowingField;

    @Column(name = "power_progression", columnDefinition = "TEXT")
    private String powerProgression;

    @Column(name = "story_beat")
    private String storyBeat;

    @Column(name = "emotional_arc", columnDefinition = "TEXT")
    private String emotionalArc;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tension_points", columnDefinition = "jsonb")
    private String tensionPoints;

    @Column(name = "chapter_goal", columnDefinition = "TEXT")
    private String chapterGoal;

    @Column(name = "payoff_design", columnDefinition = "TEXT")
    private String payoffDesign;

    @Column(name = "main_antagonist", columnDefinition = "TEXT")
    private String mainAntagonist;

    @Enumerated(EnumType.STRING)
    private OutlineStatus status = OutlineStatus.DRAFT;

    @Column(name = "overall_score")
    private Float overallScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "review_json", columnDefinition = "jsonb")
    private String reviewJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
