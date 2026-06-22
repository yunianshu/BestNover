package com.example.novel.controller;

import com.example.novel.dto.DeAiReviewRequest;
import com.example.novel.dto.DeAiReviewResponse;
import com.example.novel.service.DeAiReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class DeAiController {

    private final DeAiReviewService deAiReviewService;

    @PostMapping("/api/chapters/{chapterId}/deai/review")
    public ResponseEntity<DeAiReviewResponse> review(@PathVariable Long chapterId, @RequestBody DeAiReviewRequest request) {
        return ResponseEntity.ok(deAiReviewService.review(chapterId, request));
    }

    @GetMapping("/api/chapters/{chapterId}/deai/reviews")
    public ResponseEntity<List<DeAiReviewResponse>> list(@PathVariable Long chapterId) {
        return ResponseEntity.ok(deAiReviewService.listByChapter(chapterId));
    }
}
