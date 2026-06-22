package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class QualityReviewResponse {
    private Long reviewId;
    private Long chapterId;
    private Long versionId;
    private String reviewType;
    private Integer score;
    private Integer issueCount;
    private String summary;
    private LocalDateTime createdAt;
    private List<QualityIssueDto> issues;
}
