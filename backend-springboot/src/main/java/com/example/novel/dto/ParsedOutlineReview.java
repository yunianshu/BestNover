package com.example.novel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 大纲审查解析结果。由 OutlineReviewParser 从 Worker 响应解析得到。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsedOutlineReview {
    private boolean valid;
    private boolean passed;
    private double score;
    private String verdict;
    private String summary;
    @Builder.Default
    private List<String> weaknesses = new ArrayList<>();
    @Builder.Default
    private List<String> suggestions = new ArrayList<>();
    private String feedbackSummary;
    private Map<String, Object> raw;

    public static ParsedOutlineReview invalid(String reason) {
        ParsedOutlineReview r = new ParsedOutlineReview();
        r.valid = false;
        r.passed = false;
        r.score = 0;
        r.feedbackSummary = "审查无效: " + reason;
        return r;
    }
}
