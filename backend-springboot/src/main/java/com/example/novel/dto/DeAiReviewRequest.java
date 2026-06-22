package com.example.novel.dto;

import lombok.Data;

@Data
public class DeAiReviewRequest {
    private Long versionId;
    private String reviewMode;
}
