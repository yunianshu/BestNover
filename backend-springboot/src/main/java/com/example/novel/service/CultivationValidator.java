package com.example.novel.service;

import com.example.novel.dto.OutlineParseResult;
import com.example.novel.enums.CultivationRealm;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 仙侠境界(大纲侧)软校验(2026-06-26)。克隆 OutlineStructureValidator 的无状态 @Service 模式。
 *
 * 职责:若大纲 power_progression 出现境界/突破/进阶等线索,则要求其中至少含一个合法天梯境界名
 * (凝气/筑基/.../踏天),防止 LLM 臆造非天梯境界(如"金丹期"——仙逆天梯用"结丹")。
 *
 * 跨章"不得倒退/跳级"的硬校验在 ChapterCommitService.applyCommit(可查前值)完成;
 * 大纲侧只做廉价的结构过滤,不耗 review 配额即丢弃明显不合格候选。
 * 非仙侠项目(power_progression 不含境界线索)自动放行,零误伤。
 */
@Service
public class CultivationValidator {

    private static final String REALM_HINT =
        "凝气|筑基|结丹|元婴|化神|婴变|问鼎|窥涅|净涅|碎涅|天尊|踏天|境界|突破|进阶|修为";

    public OutlineParseResult.ValidationResult validate(OutlineParseResult outline) {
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
        boolean hasValidRealm = false;
        for (CultivationRealm r : CultivationRealm.values()) {
            if (pp.contains(r.name())) { hasValidRealm = true; break; }
        }
        if (!hasValidRealm) {
            errors.add("power_progression 提及境界/突破但无任何合法天梯境界名"
                + "(凝气/筑基/结丹/元婴/化神/婴变/问鼎/窥涅/净涅/碎涅/天尊/踏天)");
        }
        return build(errors.isEmpty(), errors);
    }

    private OutlineParseResult.ValidationResult build(boolean valid, List<String> errors) {
        return OutlineParseResult.ValidationResult.builder().valid(valid).errors(errors).build();
    }
}
