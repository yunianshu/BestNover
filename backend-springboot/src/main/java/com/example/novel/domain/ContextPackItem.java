package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_context_pack_item")
@Data
public class ContextPackItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "context_pack_id", nullable = false)
    private Long contextPackId;

    @Column(name = "item_type")
    private String itemType;

    @Column(name = "source_type")
    private String sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    private Integer priority = 0;

    @Column(name = "token_estimate")
    private Integer tokenEstimate = 0;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
