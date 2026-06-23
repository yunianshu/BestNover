package com.example.novel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 味检测结果。移植自 Node ai_flavor_detector 输出结构。
 * score: 0-10,越高越自然(与 reviewer 口径一致)。
 * issues: 定位到具体类型的问题清单。
 * penalties: 每类扣分(可解释性,回应代码审查建议)。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiFlavorResult {
    private double score;
    @Builder.Default
    private List<Issue> issues = new ArrayList<>();
    @Builder.Default
    private java.util.Map<String, Double> penalties = new java.util.HashMap<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Issue {
        private String type;
        private String severity;  // major / minor
        private String evidence;
        private String suggestion;
    }
}
