package com.example.novel.service;

import com.example.novel.dto.OutlineParseResult;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OutlineStructureValidatorTest {

    private final OutlineStructureValidator validator = new OutlineStructureValidator();

    @Test
    void validOutline_passesValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章 启程")
                .summary("主角林照夜发现断剑伏笔,决定踏上寻剑之路")
                .keyEvents(new String[]{"发现断剑", "遇到师父", "决定出发"})
                .foreshadowingField("[埋]断剑之谜(F001)")
                .powerProgression("从凡人到筑基初期")
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrors()).isEmpty();
    }

    @Test
    void emptyKeyEvents_failsValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章")
                .summary("主角出发")
                .keyEvents(new String[]{})
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("key_events"));
    }

    @Test
    void lessThanThreeKeyEvents_failsValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章")
                .summary("主角出发")
                .keyEvents(new String[]{"事件1", "事件2"})
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("至少 3 条"));
    }

    @Test
    void templatePlaceholderSummary_failsValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章")
                .summary("200字详细摘要")
                .keyEvents(new String[]{"事件1", "事件2", "事件3"})
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("模板占位"));
    }

    @Test
    void nullFields_failsValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title(null)
                .summary(null)
                .keyEvents(null)
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors().size()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void missingForeshadowingAndPowerProgression_failsValidation() {
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章")
                .summary("主角发现断剑决定出发")
                .keyEvents(new String[]{"事件1", "事件2", "事件3"})
                .build();

        OutlineParseResult.ValidationResult result = validator.validate(outline);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("foreshadowing"));
        assertThat(result.getErrors()).anyMatch(e -> e.contains("power_progression"));
    }
}
