package com.example.novel.domain;

import com.example.novel.enums.ProjectStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_project")
@Data
public class Project {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String genre;

    @Column(columnDefinition = "TEXT")
    private String style;

    @Column(name = "target_words")
    private Long targetWords;

    @Column(name = "current_words")
    private Long currentWords = 0L;

    @Enumerated(EnumType.STRING)
    private ProjectStatus status = ProjectStatus.active;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
