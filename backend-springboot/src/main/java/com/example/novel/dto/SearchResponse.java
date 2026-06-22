package com.example.novel.dto;

import lombok.Data;

import java.util.List;

@Data
public class SearchResponse {
    private String type;
    private String query;
    private List<SearchHit> results;
}
