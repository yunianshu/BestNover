package com.example.novel.dto;

import lombok.Data;

@Data
public class AutomationRequest {
    private Long projectId;
    private Long contextPackId;
    private Integer startChapterNo;
    private Integer chapterCount;
    private String mode;
    private Boolean skipReviews;
    private Boolean skipCommit;
}
