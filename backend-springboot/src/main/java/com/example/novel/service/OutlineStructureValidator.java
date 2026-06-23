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
 */
@Service
public class OutlineStructureValidator {

    /** Node 经验:模型偶尔会把这些模板占位词当摘要输出,必须拦截 */
    private static final Set<String> PLACEHOLDER_SUMMARIES = Set.of(
            "200字详细摘要", "章节摘要", "章节标题", "本章摘要", "待补充", "TODO", "事件1"
    );

    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline) {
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

        return OutlineParseResult.ValidationResult.builder()
                .valid(errors.isEmpty()).errors(errors).build();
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
