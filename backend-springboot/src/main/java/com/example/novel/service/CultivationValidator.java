package com.example.novel.service;

import com.example.novel.dto.OutlineParseResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 境界(大纲侧)软校验(2026-06-26 建;2026-06-28 改为按项目天梯)。
 *
 * 若大纲 power_progression 出现境界/突破/进阶等线索,则要求其中至少含一个**本项目天梯**
 * (由 RealmLadderService 从 bible power_system 解析)上的境界名,防止 LLM 臆造非天梯境界。
 * 天梯按项目提供,支持任意题材(仙逆 / 长生武道 / …)。
 * 跨章硬校验在 ChapterCommitService.applyCommit;大纲侧仅提示(不丢弃候选)。
 */
@Service
@RequiredArgsConstructor
public class CultivationValidator {

    private static final String REALM_HINT = "境界|突破|进阶|修为|境";

    private final RealmLadderService realmLadderService;

    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline, Long projectId) {
        List<String> errors = new ArrayList<>();
        if (outline == null || outline.getPowerProgression() == null
                || outline.getPowerProgression().isBlank()) {
            return build(true, errors);
        }
        String pp = outline.getPowerProgression();
        boolean hintsRealm = false;
        for (String kw : REALM_HINT.split("\\|")) {
            if (pp.contains(kw)) { hintsRealm = true; break; }
        }
        if (!hintsRealm) {
            return build(true, errors); // 非境界相关,放行
        }
        List<String> major = realmLadderService.getMajorLadder(projectId);
        if (major.isEmpty()) {
            return build(true, errors); // 项目无天梯,无法校验,放行
        }
        boolean hasValidRealm = major.stream().anyMatch(pp::contains);
        if (!hasValidRealm) {
            errors.add("power_progression 提及境界但不在项目天梯上: " + major);
        }
        return build(errors.isEmpty(), errors);
    }

    private OutlineParseResult.ValidationResult build(boolean valid, List<String> errors) {
        return OutlineParseResult.ValidationResult.builder().valid(valid).errors(errors).build();
    }
}
