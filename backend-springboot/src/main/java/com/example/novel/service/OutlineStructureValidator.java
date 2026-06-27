package com.example.novel.service;

import com.example.novel.dto.OutlineParseResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 大纲本地确定性结构校验器。移植自 Node outline_quality_gate。
 *
 * 调用 LLM 审查前的硬门禁:不达标的候选直接判废,不消耗 Worker 审查配额。
 * 校验项:
 *  - title/summary 非空,且不是模板占位词
 *  - key_events 至少 3 条
 *  - foreshadowing_field / power_progression 非空(spec 硬要求)
 *  - story_beat 枚举合法 + 位置匹配(阶段4,与 ai-worker prompt 软约束形成双重保险)
 */
@Service
public class OutlineStructureValidator {

    /** Node 经验:模型偶尔会把这些模板占位词当摘要输出,必须拦截 */
    private static final Set<String> PLACEHOLDER_SUMMARIES = Set.of(
            "200字详细摘要", "章节摘要", "章节标题", "本章摘要", "待补充", "TODO", "事件1"
    );

    /** story_beat 合法枚举(救猫咪15拍 + 网文扩展节拍)。 */
    private static final Set<String> VALID_STORY_BEATS = Set.of(
            "opening_image", "theme_stated", "setup", "catalyst", "debate",
            "break_into_two", "b_story", "fun_and_games", "midpoint",
            "bad_guys_close_in", "all_is_lost", "dark_night", "break_into_three",
            "finale", "final_image", "rising_action", "transition", "normal", "dark_moment"
    );

    /**
     * LLM 常见简写/别名 → 规范枚举(宽容归一化)。
     * 背景:LLM 经常输出 "rising" 而非 "rising_action"、"dark" 而非 "dark_night" 等,
     * 若直接判废会成片误杀大纲(实测第3章 4 个候选全因 "rising" 被拒)。
     * 这里把常见简写映射到合法枚举,再走白名单校验。
     */
    private static final java.util.Map<String, String> BEAT_ALIASES = java.util.Map.ofEntries(
            java.util.Map.entry("rising", "rising_action"),
            java.util.Map.entry("rise", "rising_action"),
            java.util.Map.entry("dark", "dark_night"),
            java.util.Map.entry("darknight", "dark_night"),
            java.util.Map.entry("darkmoment", "dark_moment"),
            java.util.Map.entry("all_is_lost_chapter", "all_is_lost"),
            java.util.Map.entry("climax", "finale"),
            java.util.Map.entry("resolution", "final_image"),
            java.util.Map.entry("opening", "opening_image"),
            java.util.Map.entry("inciting", "catalyst"),
            java.util.Map.entry("inciting_incident", "catalyst"),
            java.util.Map.entry("setup_chapter", "setup"),
            java.util.Map.entry("normal_chapter", "normal")
    );

    /**
     * 不带位置的校验(向后兼容):只做字段完整性,不校验 story_beat 位置。
     * 保留给历史调用方与单元测试。
     */
    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline) {
        return validate(outline, 0, 0);
    }

    /**
     * 带章节位置的完整校验(卷长缺省,向后兼容)。
     */
    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline,
                                                        int chapterNo, int totalChapters) {
        return validate(outline, chapterNo, totalChapters, 0);
    }

    /**
     * 带章节位置 + 卷长的完整校验。
     * @param volumeLen 每卷章数(>0 且 <全书时节拍按卷循环;<=0 按全书单周期)
     */
    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline,
                                                        int chapterNo, int totalChapters, int volumeLen) {
        List<String> errors = new ArrayList<>();

        if (outline == null) {
            errors.add("outline 为 null");
            return OutlineParseResult.ValidationResult.builder()
                    .valid(false).errors(errors).build();
        }

        if (isBlank(outline.getTitle())) {
            errors.add("title 缺失");
        }
        if (isBlank(outline.getSummary())) {
            errors.add("summary 缺失");
        } else if (isPlaceholder(outline.getSummary())) {
            errors.add("summary 是模板占位词: " + outline.getSummary());
        }

        String[] keyEvents = outline.getKeyEvents();
        if (keyEvents == null || keyEvents.length == 0) {
            errors.add("key_events 为空");
        } else {
            long nonBlank = java.util.Arrays.stream(keyEvents)
                    .filter(e -> e != null && !e.trim().isEmpty()).count();
            if (nonBlank < 3) {
                errors.add("key_events 至少 3 条,实际有效 " + nonBlank + " 条");
            }
        }

        if (isBlank(outline.getForeshadowingField())) {
            errors.add("foreshadowing_field 缺失(必须埋设或回收伏笔)");
        }
        if (isBlank(outline.getPowerProgression())) {
            errors.add("power_progression 缺失");
        }

        validateStoryBeat(outline.getStoryBeat(), chapterNo, totalChapters, volumeLen, errors);

        return OutlineParseResult.ValidationResult.builder()
                .valid(errors.isEmpty()).errors(errors).build();
    }

    /**
     * story_beat 校验:枚举合法性 + (可选)位置匹配。
     * 与 ai-worker 的 _compute_beat_instruction(main.py)位置→beat 映射对齐,
     * 在 LLM 不遵守 prompt 软约束时形成确定性二次校验。
     */
    private void validateStoryBeat(String storyBeat, int chapterNo, int totalChapters, int volumeLen, List<String> errors) {
        if (isBlank(storyBeat)) {
            // story_beat 非必填(历史大纲可能缺),不强求;留待 LLM 审查把关
            return;
        }
        String normalized = storyBeat.trim().toLowerCase().replace("-", "_").replace(" ", "_");
        // 宽容归一化:LLM 常输出 "rising"/"dark" 等简写,映射到规范枚举避免成片误杀
        String aliased = BEAT_ALIASES.getOrDefault(normalized, normalized);
        if (!VALID_STORY_BEATS.contains(aliased)) {
            errors.add("story_beat 非法枚举值: " + storyBeat
                    + "(合法: catalyst/midpoint/all_is_lost/finale/rising_action/transition 等)");
            return;
        }
        normalized = aliased; // 后续位置匹配用规范值
        // 位置匹配:仅在 chapterNo 与 totalChapters 都有效时启用
        if (chapterNo <= 0 || totalChapters <= 0) {
            return;
        }
        String expected = expectedBeatForPosition(chapterNo, totalChapters, volumeLen);
        if (expected == null) {
            return;
        }
        if (!isAcceptableBeat(normalized, expected)) {
            errors.add(String.format(
                    "story_beat 位置不匹配: 第%d章(共%d章)应为「%s」附近节拍,实际为「%s」",
                    chapterNo, totalChapters, expected, normalized));
        }
    }

    /**
     * 按章节在全卷中的位置,强制对应叙事节拍(镜像 ai-worker _compute_beat_instruction)。
     *
     * 节拍多样性修复:此前上升期(第3~tot-4章)一律返回 null(不强制),导致 LLM 全填
     * rising_action,实测连续 25 章单调。现按周期性子结构细分,与 ai-worker 算法一致:
     * 周期 P=max(5, round(tot/20)),周期内 pos 0~P-4→rising_action,
     * pos P-3~P-2→fun_and_games,pos P-1→bad_guys_close_in。
     */
    static String expectedBeatForPosition(int chapterNo, int total) {
        return expectedBeatForPosition(chapterNo, total, 0);
    }

    static String expectedBeatForPosition(int chapterNo, int total, int volumeLen) {
        int tot0 = total > 0 ? total : 20;
        // 卷级节拍:每卷自成完整 Save-the-Cat 周期(镜像 ai-worker _compute_beat_instruction)
        int n, tot;
        if (volumeLen > 0 && volumeLen < tot0) {
            n = ((chapterNo - 1) % volumeLen) + 1;
            tot = volumeLen;
        } else {
            n = chapterNo;
            tot = tot0;
        }
        if (n == 1 || n == 2) {
            return "catalyst";           // 开端
        }
        if (n >= tot) {
            return "finale";              // 终局
        }
        if (n >= tot - 1) {
            return "finale";              // 终局高潮
        }
        if (n >= tot - 2) {
            return "all_is_lost";         // 至暗时刻
        }
        if (n >= tot - 4) {
            return "dark_night";          // 低谷反弹
        }
        if (n == Math.max(3, tot / 2)) {
            return "midpoint";            // 中点转折(仅此1章)
        }
        // 上升期:周期性子结构(与 ai-worker _compute_beat_instruction 完全一致)
        int p = Math.max(5, Math.round(tot / 20.0f));
        int pos = (n - 3) % p;
        if (pos == p - 1) {
            return "bad_guys_close_in";   // 周期内小高潮
        }
        if (pos >= p - 3) {
            return "fun_and_games";       // 上升期换节奏
        }
        return "rising_action";           // 上升期主线推进
    }

    /**
     * 位置匹配的宽容规则:允许"期望节拍"及其相邻节拍。
     * 例如中点章期望 midpoint,bad_guys_close_in/all_is_lost 等转折型也可接受;
     * 但中点章填 transition(纯过渡)或 setup(铺垫)等非转折节拍则拒绝。
     * 这样既防止注水腰,又容忍 LLM 在转折点附近的合理偏移。
     */
    private static boolean isAcceptableBeat(String actual, String expected) {
        if (actual.equals(expected)) {
            return true;
        }
        // 关键转折点位置,允许一组相邻转折型节拍
        switch (expected) {
            case "catalyst":
                return actual.equals("opening_image") || actual.equals("setup")
                        || actual.equals("theme_stated") || actual.equals("break_into_two");
            case "rising_action":
                // 上升期主线:容忍 LLM 在周期边界偏移到相邻节拍
                return actual.equals("fun_and_games") || actual.equals("b_story")
                        || actual.equals("debate") || actual.equals("bad_guys_close_in");
            case "fun_and_games":
                // 上升期换节奏:容忍偏移到相邻的上升/支线节拍
                return actual.equals("rising_action") || actual.equals("b_story")
                        || actual.equals("bad_guys_close_in");
            case "bad_guys_close_in":
                // 周期内小高潮:容忍偏移到张力型相邻节拍
                return actual.equals("fun_and_games") || actual.equals("rising_action")
                        || actual.equals("midpoint") || actual.equals("all_is_lost");
            case "midpoint":
                return actual.equals("bad_guys_close_in") || actual.equals("fun_and_games");
            case "all_is_lost":
                return actual.equals("bad_guys_close_in") || actual.equals("dark_night")
                        || actual.equals("dark_moment");
            case "dark_night":
                return actual.equals("all_is_lost") || actual.equals("break_into_three");
            case "finale":
                return actual.equals("break_into_three") || actual.equals("final_image");
            default:
                return true; // 意外的 expected 值:宽容,留 LLM 审查把关
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static boolean isPlaceholder(String summary) {
        String trimmed = summary.trim();
        if (trimmed.length() > 30) {
            return false; // 占位词都很短
        }
        return PLACEHOLDER_SUMMARIES.contains(trimmed);
    }
}
