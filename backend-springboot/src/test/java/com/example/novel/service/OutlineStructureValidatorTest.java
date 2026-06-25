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

    // ───────── 节拍多样性修复:上升期周期性子结构 ─────────

    @Test
    void expectedBeat_periodicSubstructure_200chapters() {
        // 全书200章,P=max(5,round(200/20))=10。周期内:
        // pos 0-6 → rising_action,pos 7-8 → fun_and_games,pos 9 → bad_guys_close_in
        // 第3章 pos=0 → rising_action
        assertThat(OutlineStructureValidator.expectedBeatForPosition(3, 200)).isEqualTo("rising_action");
        // 第9章 pos=6 → rising_action(周期内最后一段主线)
        assertThat(OutlineStructureValidator.expectedBeatForPosition(9, 200)).isEqualTo("rising_action");
        // 第10章 pos=7 → fun_and_games
        assertThat(OutlineStructureValidator.expectedBeatForPosition(10, 200)).isEqualTo("fun_and_games");
        // 第11章 pos=8 → fun_and_games
        assertThat(OutlineStructureValidator.expectedBeatForPosition(11, 200)).isEqualTo("fun_and_games");
        // 第12章 pos=9 → bad_guys_close_in(周期内小高潮)
        assertThat(OutlineStructureValidator.expectedBeatForPosition(12, 200)).isEqualTo("bad_guys_close_in");
        // 第13章 pos=0 → 新周期开始,rising_action
        assertThat(OutlineStructureValidator.expectedBeatForPosition(13, 200)).isEqualTo("rising_action");
    }

    @Test
    void expectedBeat_anchorsUnchanged_200chapters() {
        // 关键锚点不变
        assertThat(OutlineStructureValidator.expectedBeatForPosition(1, 200)).isEqualTo("catalyst");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(2, 200)).isEqualTo("catalyst");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(100, 200)).isEqualTo("midpoint");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(196, 200)).isEqualTo("dark_night");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(198, 200)).isEqualTo("all_is_lost");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(200, 200)).isEqualTo("finale");
    }

    @Test
    void expectedBeat_20chapters_period5() {
        // 全书20章,P=max(5,round(20/20))=5。周期内 pos 0-1→rising, pos 2-3→fun_and_games, pos 4→bad_guys
        // 中点 max(3,10)=10
        assertThat(OutlineStructureValidator.expectedBeatForPosition(3, 20)).isEqualTo("rising_action");
        assertThat(OutlineStructureValidator.expectedBeatForPosition(5, 20)).isEqualTo("fun_and_games");   // pos=2
        assertThat(OutlineStructureValidator.expectedBeatForPosition(7, 20)).isEqualTo("bad_guys_close_in"); // pos=4
        assertThat(OutlineStructureValidator.expectedBeatForPosition(10, 20)).isEqualTo("midpoint");
    }

    @Test
    void validate_risingPeriod_notAllSameBeat() {
        // 节拍多样性核心验证:200章的前27章,beat 不应全是 rising_action
        // 抽样几个 fun_and_games / bad_guys_close_in 位置,校验器应强制这些章填对应节拍
        OutlineParseResult fg = validOutlineWithBeat("fun_and_games");
        assertThat(validator.validate(fg, 10, 200).isValid()).isTrue();   // pos=7 期望 fun_and_games
        OutlineParseResult bg = validOutlineWithBeat("bad_guys_close_in");
        assertThat(validator.validate(bg, 12, 200).isValid()).isTrue();   // pos=9 期望 bad_guys_close_in
        // 同样这些位置填 rising_action 也应通过(宽容规则:fun_and_games 容忍 rising_action)
        OutlineParseResult rising = validOutlineWithBeat("rising_action");
        assertThat(validator.validate(rising, 10, 200).isValid()).isTrue();
        assertThat(validator.validate(rising, 12, 200).isValid()).isTrue();
    }

    @Test
    void validate_funAndGamesPosition_transitionRejected() {
        // fun_and_games 位置填纯 transition(过渡)应拒绝——避免 LLM 在换节奏位偷懒写过渡
        OutlineParseResult outline = validOutlineWithBeat("transition");
        OutlineParseResult.ValidationResult result = validator.validate(outline, 10, 200); // pos=7 期望 fun_and_games
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).anyMatch(e -> e.contains("story_beat 位置不匹配"));
    }
}
