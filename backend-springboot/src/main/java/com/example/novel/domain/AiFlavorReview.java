package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "novel_ai_flavor_review")
@Data
public class AiFlavorReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "chapter_id", nullable = false)
    private Long chapterId;

    @Column(name = "version_id")
    private Long versionId;

    @Column(name = "ai_flavor_score")
    private Integer aiFlavorScore;

    @Column(name = "cliche_score")
    private Integer clicheScore;

    @Column(name = "explanation_score")
    private Integer explanationScore;

    @Column(name = "rhythm_score")
    private Integer rhythmScore;

    @Column(name = "dialogue_score")
    private Integer dialogueScore;

    @Column(name = "emotion_score")
    private Integer emotionScore;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "reviewId", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<AiFlavorIssue> issues = new ArrayList<>();
}
