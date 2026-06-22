package com.example.novel.dto;

import lombok.Data;

@Data
public class SearchHit {
    private String targetType;
    private Long targetId;
    private String title;
    private String text;
    private Double score;
}
