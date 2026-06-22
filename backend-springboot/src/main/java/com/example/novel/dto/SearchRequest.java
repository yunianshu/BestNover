package com.example.novel.dto;

import lombok.Data;

@Data
public class SearchRequest {
    private String query;
    private String targetType;
    private Integer limit = 10;
}
