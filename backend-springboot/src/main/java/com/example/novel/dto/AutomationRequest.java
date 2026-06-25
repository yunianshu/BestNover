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
    /**
     * 纯大纲模式:只生成 1..N 章大纲(过审后落库),跳过正文/审稿/commit。
     * 用于大纲质量端到端验证,大幅降低成本与时间。默认 false。
     */
    private Boolean outlineOnly;
}
