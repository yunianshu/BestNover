package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_forbidden_phrase")
@Data
public class ForbiddenPhrase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String phrase;

    @Column(name = "phrase_type")
    private String phraseType;

    private String severity;

    @Column(name = "max_count_per_chapter")
    private Integer maxCountPerChapter = 0;

    @Column(name = "replacement_strategy", columnDefinition = "TEXT")
    private String replacementStrategy;

    private Boolean enabled = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
