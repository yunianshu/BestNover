package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_author_style_profile")
@Data
public class AuthorStyleProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "style_name")
    private String styleName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "sentence_rhythm", columnDefinition = "TEXT")
    private String sentenceRhythm;

    @Column(name = "dialogue_style", columnDefinition = "TEXT")
    private String dialogueStyle;

    @Column(name = "narration_style", columnDefinition = "TEXT")
    private String narrationStyle;

    @Column(name = "emotion_style", columnDefinition = "TEXT")
    private String emotionStyle;

    @Column(name = "action_style", columnDefinition = "TEXT")
    private String actionStyle;

    @Column(name = "preferred_patterns", columnDefinition = "TEXT")
    private String preferredPatterns;

    @Column(name = "forbidden_patterns", columnDefinition = "TEXT")
    private String forbiddenPatterns;

    @Column(name = "good_samples", columnDefinition = "TEXT")
    private String goodSamples;

    @Column(name = "bad_samples", columnDefinition = "TEXT")
    private String badSamples;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
