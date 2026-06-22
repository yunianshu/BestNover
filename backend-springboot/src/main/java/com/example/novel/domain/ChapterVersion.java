package com.example.novel.domain;

import com.example.novel.enums.ChapterVersionStatus;
import com.example.novel.enums.ChapterVersionType;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_chapter_version")
@Data
public class ChapterVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chapter_id", nullable = false)
    private Long chapterId;

    @Column(name = "version_no", nullable = false)
    private Integer versionNo;

    @Column(name = "version_type")
    @Enumerated(EnumType.STRING)
    private ChapterVersionType versionType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "quality_score")
    private Integer qualityScore;

    @Enumerated(EnumType.STRING)
    private ChapterVersionStatus status = ChapterVersionStatus.active;

    @Column(name = "created_by")
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
