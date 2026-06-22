package com.example.novel.domain;

import com.example.novel.enums.IssueSeverity;
import com.example.novel.enums.IssueStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_ai_flavor_issue")
@Data
public class AiFlavorIssue {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "issue_type")
    private String issueType;

    @Enumerated(EnumType.STRING)
    private IssueSeverity severity;

    @Column(columnDefinition = "TEXT")
    private String location;

    @Column(name = "original_text", columnDefinition = "TEXT")
    private String originalText;

    @Column(columnDefinition = "TEXT")
    private String problem;

    @Column(columnDefinition = "TEXT")
    private String suggestion;

    @Column(name = "revised_text", columnDefinition = "TEXT")
    private String revisedText;

    @Enumerated(EnumType.STRING)
    private IssueStatus status = IssueStatus.pending;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
