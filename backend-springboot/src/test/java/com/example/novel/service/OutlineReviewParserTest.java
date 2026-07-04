package com.example.novel.service;

import com.example.novel.config.NovelGateProperties;
import com.example.novel.dto.ParsedOutlineReview;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class OutlineReviewParserTest {

    @Mock
    private NovelGateProperties gateProperties;
    private OutlineReviewParser parser;

    @BeforeEach
    void setUp() {
        lenient().when(gateProperties.getOutlinePassScore()).thenReturn(8.0);
        parser = new OutlineReviewParser(gateProperties);
    }

    @Test
    void scoreAtOrAbovePass_isApproved() {
        Map<String, Object> review = Map.of(
                "overall_score", 8.0,
                "verdict", "通过",
                "summary", "结构完整推进明确");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isPassed()).isTrue();
        assertThat(result.getScore()).isEqualTo(8.0);
    }

    @Test
    void scoreBelowPass_isRejected() {
        Map<String, Object> review = Map.of(
                "overall_score", 7.5,
                "verdict", "需修改",
                "summary", "节奏拖沓");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isPassed()).isFalse();
        assertThat(result.getScore()).isEqualTo(7.5);
    }

    @Test
    void missingScore_markedInvalid() {
        Map<String, Object> review = Map.of("verdict", "通过");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isPassed()).isFalse();
        assertThat(result.isValid()).isFalse();
    }

    @Test
    void nonNumericScore_markedInvalid() {
        Map<String, Object> review = Map.of("overall_score", "优秀");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isPassed()).isFalse();
        assertThat(result.isValid()).isFalse();
    }

    @Test
    void nanScore_markedInvalid() {
        Map<String, Object> review = Map.of("overall_score", "NaN");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isPassed()).isFalse();
        assertThat(result.isValid()).isFalse();
    }

    @Test
    void scoreStringWithSlash_isParsed() {
        // Node 偶尔输出 "8.5/10" 格式
        Map<String, Object> review = Map.of("overall_score", "8.5/10");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getScore()).isEqualTo(8.5);
        assertThat(result.isPassed()).isTrue();
    }

    @Test
    void scoreStringWithHundredDenominator_isNormalized() {
        Map<String, Object> review = Map.of("overall_score", "85/100");

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getScore()).isEqualTo(8.5);
    }

    @Test
    void outOfRangeScore_isClamped() {
        ParsedOutlineReview high = parser.parse(Map.of("overall_score", 12));
        ParsedOutlineReview low = parser.parse(Map.of("overall_score", -1));

        assertThat(high.isValid()).isTrue();
        assertThat(high.getScore()).isEqualTo(10.0);
        assertThat(low.isValid()).isTrue();
        assertThat(low.getScore()).isEqualTo(0.0);
    }

    @Test
    void extractWeaknessesAndSuggestions() {
        Map<String, Object> review = Map.of(
                "overall_score", 6.0,
                "verdict", "需重写",
                "weaknesses", java.util.List.of("伏笔悬空", "节奏拖沓"),
                "suggestions", java.util.List.of("补回收情节"));

        ParsedOutlineReview result = parser.parse(review);

        assertThat(result.getWeaknesses()).containsExactly("伏笔悬空", "节奏拖沓");
        assertThat(result.getSuggestions()).containsExactly("补回收情节");
        // 失败时汇总反馈应含最高优先级问题
        assertThat(result.getFeedbackSummary()).contains("伏笔悬空");
    }
}
