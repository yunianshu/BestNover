package com.example.novel.domain;

import com.example.novel.enums.TaskPriority;
import com.example.novel.enums.TaskStatus;
import com.example.novel.enums.TaskType;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_task")
@Data
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type")
    private TaskType taskType;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private TaskPriority priority = TaskPriority.medium;

    @Enumerated(EnumType.STRING)
    private TaskStatus status = TaskStatus.pending;

    @Column(name = "related_chapter_no")
    private Integer relatedChapterNo;

    @Column(name = "related_character_ids", columnDefinition = "TEXT")
    private String relatedCharacterIds;

    @Column(name = "related_foreshadowing_ids", columnDefinition = "TEXT")
    private String relatedForeshadowingIds;

    @Column(name = "due_chapter_no")
    private Integer dueChapterNo;

    @Column(columnDefinition = "TEXT")
    private String result;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
