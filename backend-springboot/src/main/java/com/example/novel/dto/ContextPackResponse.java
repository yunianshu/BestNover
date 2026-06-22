package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ContextPackResponse {
    private Long contextPackId;
    private Long projectId;
    private Long taskId;
    private Integer chapterNo;
    private String title;
    private String content;
    private Integer tokenEstimate;
    private String status;
    private LocalDateTime createdAt;
    private List<ContextPackItemResponse> items;
}
