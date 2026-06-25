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

    // ───────── 阶段4:story_beat 校验 ─────────

    private OutlineParseResult validOutlineWithBeat(String beat) {
        return OutlineParseResult.builder()
                .title("第一章 启程")
                .summary("主角林照夜发现断剑伏笔,决定踏上寻剑之路")
                .keyEvents(new String[]{"发现断剑", "遇到师父", "决定出发"})
                .foreshadowingField("[埋]断剑之谜(F001)")
                .powerProgression("从凡人到筑基初期")
                .storyBeat(beat)
                .build();
    }

    @Test
    void beatLegacyValidate_ignoresPosition_whenNoChapterNo() {
        // 无参重载:不校验位置,合法枚举即可通过
        OutlineParseResult outline = validOutlineWithBeat("transition");
        OutlineParseResult.ValidationResult result = validator.validate(outline);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatChapter1_catalystAccepted() {
        OutlineParseResult outline = validOutlineWithBeat("catalyst");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 1, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatChapter1_setupAcceptedAsNeighbor() {
        // 第1章期望 catalyst,相邻 setup/theme_stated/opening_image 可接受
        OutlineParseResult outline = validOutlineWithBeat("setup");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 1, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatChapter1_transitionRejected() {
        // 第1章填纯过渡 transition → 注水腰风险,拒绝
        OutlineParseResult outline = validOutlineWithBeat("transition");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 1, 20);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("story_beat 位置不匹配"));
    }

    @Test
    void beatMidpointChapter_midpointAccepted() {
        // 共20章,midpoint = max(3, 20/2) = 第10章
        OutlineParseResult outline = validOutlineWithBeat("midpoint");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 10, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatMidpointChapter_badGuysCloseInAcceptedAsNeighbor() {
        OutlineParseResult outline = validOutlineWithBeat("bad_guys_close_in");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 10, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatMidpointChapter_transitionRejected() {
        OutlineParseResult outline = validOutlineWithBeat("transition");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 10, 20);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("midpoint"));
    }

    @Test
    void beatFinalChapter_finaleAccepted() {
        OutlineParseResult outline = validOutlineWithBeat("finale");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 20, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatAllIsLostChapter_accepted() {
        // 共20章,all_is_lost = tot-2 = 第18章
        OutlineParseResult outline = validOutlineWithBeat("all_is_lost");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 18, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatRisingPeriod_anyValidEnumAccepted() {
        // 上升期(如第5章,共20章)无强制节拍,任何合法枚举通过
        OutlineParseResult outline = validOutlineWithBeat("rising_action");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 5, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatInvalidEnum_rejected() {
        OutlineParseResult outline = validOutlineWithBeat("impossible_choice");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 5, 20);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("非法枚举值"));
    }

    @Test
    void beatAliasRising_normalizedToRisingAction() {
        // 回归:LLM 常输出 "rising" 而非 "rising_action",此前会成片误杀大纲
        // 上升期(第5章/共20章)应通过
        OutlineParseResult outline = validOutlineWithBeat("rising");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 5, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatAliasDark_normalizedToDarkNight() {
        // "dark" → dark_night,低谷期(tot-4=16章/共20)可接受
        OutlineParseResult outline = validOutlineWithBeat("dark");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 16, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatAliasClimax_normalizedToFinale() {
        // "climax" → finale,终章可接受
        OutlineParseResult outline = validOutlineWithBeat("climax");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 20, 20);
        assertThat(result.isValid()).isTrue();
    }

    @Test
    void beatGibberish_stillRejectedAfterAliasCheck() {
        // 别名表里没有的瞎写仍应被拒
        OutlineParseResult outline = validOutlineWithBeat("totally_invalid_beat");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 5, 20);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("非法枚举值"));
    }

    @Test
    void beatNullChapterOrTotal_onlyChecksEnum() {
        // chapterNo 或 totalChapters <=0 时:只校验枚举,不校验位置(降级)
        OutlineParseResult okEnum = validOutlineWithBeat("transition");
        // chapterNo=0
        assertThat(validator.validate(okEnum, 0, 20).isValid()).isTrue();
        // total=0
        assertThat(validator.validate(okEnum, 5, 0).isValid()).isTrue();
    }

    @Test
    void beatMissingStoryBeat_passesValidation() {
        // story_beat 非必填,缺失时不报错(留 LLM 审查把关)
        OutlineParseResult outline = OutlineParseResult.builder()
                .title("第一章")
                .summary("主角出发寻找真相")
                .keyEvents(new String[]{"事件1", "事件2", "事件3"})
                .foreshadowingField("[埋]谜团(F001)")
                .powerProgression("实力提升")
                .build();
        OutlineParseResult.ValidationResult result = validator.validate(outline, 1, 20);
        assertThat(result.isValid()).isTrue();
    }
}
