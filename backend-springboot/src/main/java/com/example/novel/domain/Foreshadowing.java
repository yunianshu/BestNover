package com.example.novel.domain;

import com.example.novel.enums.ForeshadowingStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_foreshadowing", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"project_id", "code"})
})
@Data
public class Foreshadowing {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String title;

    private String type;

    @Column(name = "planted_chapter_no")
    private Integer plantedChapterNo;

    @Column(name = "current_status")
    @Enumerated(EnumType.STRING)
    private ForeshadowingStatus currentStatus = ForeshadowingStatus.未埋设;

    @Column(name = "expected_payoff_chapter_no")
    private Integer expectedPayoffChapterNo;

    @Column(name = "actual_payoff_chapter_no")
    private Integer actualPayoffChapterNo;

    @Column(name = "payoff_method", columnDefinition = "TEXT")
    private String payoffMethod;

    @Column(name = "related_characters", columnDefinition = "TEXT")
    private String relatedCharacters;

    @Column(name = "related_items", columnDefinition = "TEXT")
    private String relatedItems;

    @Column(name = "risk_level")
    private String riskLevel;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
