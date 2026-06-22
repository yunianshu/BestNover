package com.example.novel.dto;

import lombok.Data;

@Data
public class QualityReviewRequest {
    private Long versionId;
    private String reviewMode;
}
