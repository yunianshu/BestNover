package com.example.novel.dto;

import lombok.Data;

@Data
public class ContextPackItemResponse {
    private Long id;
    private String itemType;
    private String sourceType;
    private Long sourceId;
    private String title;
    private String content;
    private Integer priority;
    private Integer tokenEstimate;
}
