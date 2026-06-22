package com.example.novel.controller;

import com.example.novel.dto.QualityReviewRequest;
import com.example.novel.dto.QualityReviewResponse;
import com.example.novel.service.QualityReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class QualityController {

    private final QualityReviewService qualityReviewService;

    @PostMapping("/api/chapters/{chapterId}/quality/review")
    public ResponseEntity<QualityReviewResponse> review(@PathVariable Long chapterId, @RequestBody QualityReviewRequest request) {
        return ResponseEntity.ok(qualityReviewService.review(chapterId, request));
    }

    @GetMapping("/api/chapters/{chapterId}/quality/reviews")
    public ResponseEntity<List<QualityReviewResponse>> list(@PathVariable Long chapterId) {
        return ResponseEntity.ok(qualityReviewService.listByChapter(chapterId));
    }
}
