package com.example.novel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Worker 生成大纲后,后端解析出的结构化大纲。
 * 用于本地结构校验(OutlineStructureValidator)和落库。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutlineParseResult {
    private String title;
    private String summary;
    private String[] keyEvents;
    private String[] charactersInvolved;
    private String location;
    private String mood;
    private String chapterHook;
    private String foreshadowingField;
    private String powerProgression;
    private String storyBeat;
    private String emotionalArc;
    private String[] tensionPoints;
    private String chapterGoal;
    private String payoffDesign;
    private String mainAntagonist;

    /**
     * 本地确定性预检结果。校验不通过视为不合格,不落盘、不走 LLM 审查。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ValidationResult {
        private boolean valid;
        @Builder.Default
        private List<String> errors = new ArrayList<>();

        public boolean isValid() { return valid; }
        public List<String> getErrors() { return errors; }
    }
}
