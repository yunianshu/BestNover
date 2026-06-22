package com.example.novel.controller;

import com.example.novel.dto.SearchRequest;
import com.example.novel.dto.SearchResponse;
import com.example.novel.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SearchController {

    private final SearchService searchService;

    @PostMapping("/api/projects/{projectId}/search/fulltext")
    public ResponseEntity<SearchResponse> fulltext(@PathVariable Long projectId, @RequestBody SearchRequest request) {
        return ResponseEntity.ok(searchService.fulltext(projectId, request));
    }

    @PostMapping("/api/projects/{projectId}/search/vector")
    public ResponseEntity<SearchResponse> vector(@PathVariable Long projectId, @RequestBody SearchRequest request) {
        return ResponseEntity.ok(searchService.vector(projectId, request));
    }
}
