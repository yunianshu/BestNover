package com.example.novel.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "novel_character_state")
@Data
public class CharacterState {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "character_id", nullable = false)
    private Long characterId;

    @Column(name = "chapter_no")
    private Integer chapterNo;

    @Column(name = "current_location")
    private String currentLocation;

    @Column(name = "physical_state", columnDefinition = "TEXT")
    private String physicalState;

    @Column(name = "mental_state", columnDefinition = "TEXT")
    private String mentalState;

    @Column(name = "known_information", columnDefinition = "TEXT")
    private String knownInformation;

    @Column(name = "unknown_information", columnDefinition = "TEXT")
    private String unknownInformation;

    @Column(name = "relationship_state", columnDefinition = "TEXT")
    private String relationshipState;

    @Column(name = "current_goal", columnDefinition = "TEXT")
    private String currentGoal;

    @Column(name = "status_note", columnDefinition = "TEXT")
    private String statusNote;

    @Column(name = "current_realm", length = 50)
    private String currentRealm;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
