package com.example.novel.domain;

import com.example.novel.enums.CommitStatus;
import com.fasterxml.jackson.annotation.JsonRawValue;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_chapter_commit")
@Data
public class ChapterCommit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "chapter_id")
    private Long chapterId;

    @Column(name = "version_id")
    private Long versionId;

    @Column(name = "commit_json", nullable = false)
    @JdbcTypeCode(SqlTypes.JSON)
    @JsonRawValue
    private String commitJson;

    @Enumerated(EnumType.STRING)
    private CommitStatus status = CommitStatus.pending;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;
}
