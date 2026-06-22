package com.example.novel.domain;

import com.example.novel.enums.PlotThreadStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_plot_thread")
@Data
public class PlotThread {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    private String code;

    private String title;

    @Column(name = "thread_type")
    private String threadType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_chapter_no")
    private Integer startChapterNo;

    @Column(name = "expected_end_chapter_no")
    private Integer expectedEndChapterNo;

    @Column(name = "actual_end_chapter_no")
    private Integer actualEndChapterNo;

    @Column(name = "current_status")
    @Enumerated(EnumType.STRING)
    private PlotThreadStatus currentStatus;

    @Column(name = "related_characters", columnDefinition = "TEXT")
    private String relatedCharacters;

    @Column(name = "related_foreshadowings", columnDefinition = "TEXT")
    private String relatedForeshadowings;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
