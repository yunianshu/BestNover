package com.example.novel.domain;

import com.example.novel.enums.ContextPackStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "novel_context_pack")
@Data
public class ContextPack {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "task_id")
    private Long taskId;

    @Column(name = "chapter_no")
    private Integer chapterNo;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "token_estimate")
    private Integer tokenEstimate = 0;

    @Enumerated(EnumType.STRING)
    private ContextPackStatus status = ContextPackStatus.created;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "contextPackId", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<ContextPackItem> items = new ArrayList<>();
}
