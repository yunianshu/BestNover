package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class DeAiReviewResponse {
    private Long reviewId;
    private Long chapterId;
    private Long versionId;
    private Integer aiFlavorScore;
    private Integer clicheScore;
    private Integer explanationScore;
    private Integer rhythmScore;
    private Integer dialogueScore;
    private Integer emotionScore;
    private Integer issueCount;
    private String summary;
    private LocalDateTime createdAt;
    private List<AiFlavorIssueDto> issues;
}
