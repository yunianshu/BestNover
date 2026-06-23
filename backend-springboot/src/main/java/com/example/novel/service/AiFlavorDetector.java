package com.example.novel.service;

import com.example.novel.dto.AiFlavorResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 味本地确定性检测器(Phase 2)。移植自 Node ai_flavor_detector.py。
 *
 * 不耗 API,速度快,结果稳定。在 reviewer 调 LLM 前作为快速预筛,
 * 检测结果作为 local_analysis.ai_flavor_detection 注入 prompt。
 *
 * 词表在构造时从 classpath:ai_flavor_lexicon.json 加载(支持 new 实例化的单元测试)。
 */
@Service
@Slf4j
public class AiFlavorDetector {

    private final ObjectMapper mapper = new ObjectMapper();

    private List<Pattern> parallelPatterns = List.of();
    private List<String> summaryEndingPhrases = List.of();
    private List<String> adjectivePileup = List.of();
    private List<String> metaNarration = List.of();
    private List<String> microExpressionCliche = List.of();
    private List<String> softAdverb = List.of();
    private List<String> tellingVerbs = List.of();
    private List<String> essayConnective = List.of();
    private List<String> simileMarkers = List.of();

    public AiFlavorDetector() {
        loadLexicon();
    }

    void loadLexicon() {
        try {
            Map<String, Object> lex = mapper.readValue(
                    new ClassPathResource("ai_flavor_lexicon.json").getInputStream(), Map.class);
            parallelPatterns = compilePatterns(asStrList(lex.get("parallel_patterns")));
            summaryEndingPhrases = asStrList(lex.get("summary_ending_phrases"));
            adjectivePileup = asStrList(lex.get("adjective_pileup"));
            metaNarration = asStrList(lex.get("meta_narration"));
            microExpressionCliche = asStrList(lex.get("micro_expression_cliche"));
            softAdverb = asStrList(lex.get("soft_adverb"));
            tellingVerbs = asStrList(lex.get("telling_verbs"));
            essayConnective = asStrList(lex.get("essay_connective"));
            simileMarkers = asStrList(lex.get("simile_markers"));
            log.info("AI味词表加载完成: parallel={}, summary={}, adj={}, meta={}",
                    parallelPatterns.size(), summaryEndingPhrases.size(),
                    adjectivePileup.size(), metaNarration.size());
        } catch (Exception e) {
            log.warn("AI味词表加载失败,使用空词表: {}", e.getMessage());
        }
    }

    public AiFlavorResult detect(String text) {
        if (text == null || text.isBlank()) {
            return AiFlavorResult.builder().score(10.0).issues(List.of()).penalties(new HashMap<>()).build();
        }
        List<AiFlavorResult.Issue> issues = new ArrayList<>();
        Map<String, Double> penalties = new HashMap<>();

        // 1. 排比抒情(major)
        for (Pattern p : parallelPatterns) {
            Matcher m = p.matcher(text);
            if (m.find()) {
                issues.add(issue("parallel_sentiment", "major", m.group(),
                        "打破排比工整,改为长短句交替 + 具体动作"));
                penalties.merge("parallel_sentiment", 1.0, Double::sum);
                break;
            }
        }

        // 2. 总结性结尾(major)— 只查最后 300 字
        String tail = text.length() > 300 ? text.substring(text.length() - 300) : text;
        for (String phrase : summaryEndingPhrases) {
            if (tail.contains(phrase)) {
                issues.add(issue("summary_ending", "major", phrase,
                        "章末禁止总结收尾,改为未决威胁或未说出口的话"));
                penalties.merge("summary_ending", 1.5, Double::sum);
                break;
            }
        }

        // 3. 形容词堆砌(minor)— 密度 >= 2/千字
        int adjHits = adjectivePileup.stream().mapToInt(w -> countOccurrences(text, w)).sum();
        double adjDensity = perKanji(text, adjHits);
        if (adjDensity >= 2.0) {
            issues.add(issue("adjective_pileup", "minor",
                    String.format("高频AI形容词密度 %.1f/千字", adjDensity),
                    "删除空泛形容词,替换为可感感官细节"));
            penalties.put("adjective_pileup", 0.8);
        }

        // 4. 元叙述(major)
        for (String phrase : metaNarration) {
            if (text.contains(phrase)) {
                issues.add(issue("meta_narration", "major", phrase, "删除生成痕迹/元叙述"));
                penalties.merge("meta_narration", 1.5, Double::sum);
                break;
            }
        }

        // 5. 套路微表情(major)— 计数 >= 2
        long microHits = microExpressionCliche.stream().filter(text::contains).count();
        if (microHits >= 2) {
            issues.add(issue("micro_expression_cliche", "major",
                    "套路微表情命中 " + microHits + " 处",
                    "删套路微表情,用动作/对白/环境外化情绪"));
            penalties.put("micro_expression_cliche", 1.0);
        }

        // 6. 告知而非展示(minor)— 密度 >= 1/千字
        int tellHits = tellingVerbs.stream().mapToInt(v -> countOccurrences(text, v)).sum();
        double tellDensity = perKanji(text, tellHits);
        if (tellDensity >= 1.0) {
            issues.add(issue("telling_not_showing", "minor",
                    String.format("'感到/意识到'类告知密度 %.1f/千字", tellDensity),
                    "用动作和物象替代直接告知情绪"));
            penalties.put("telling_not_showing", 0.6);
        }

        // 7. 软调副词(minor)— >= 4 处
        int softHits = softAdverb.stream().mapToInt(w -> countOccurrences(text, w)).sum();
        if (softHits >= 4) {
            issues.add(issue("soft_adverb_overuse", "minor",
                    "软调副词命中 " + softHits + " 处",
                    "删冗余副词,让动词本身承担质感"));
            penalties.put("soft_adverb_overuse", 0.4);
        }

        // 8. 议论文连接词(major)
        for (String phrase : essayConnective) {
            if (text.contains(phrase)) {
                issues.add(issue("essay_connective", "major", phrase,
                        "删除议论文连接词,让叙事本身推进"));
                penalties.merge("essay_connective", 1.0, Double::sum);
                break;
            }
        }

        // 9. 比喻堆砌(minor)— >= 3 处
        int simileHits = simileMarkers.stream().mapToInt(w -> countOccurrences(text, w)).sum();
        if (simileHits >= 3) {
            issues.add(issue("simile_overuse", "minor",
                    "比喻标记命中 " + simileHits + " 处",
                    "精简比喻,改用直接动作与具象细节"));
            penalties.put("simile_overuse", 0.4);
        }

        // 综合分数
        double totalPenalty = penalties.values().stream().mapToDouble(Double::doubleValue).sum();
        double score = Math.max(0.0, 10.0 - totalPenalty);

        return AiFlavorResult.builder()
                .score(score)
                .issues(issues)
                .penalties(penalties)
                .build();
    }

    private static AiFlavorResult.Issue issue(String type, String severity, String evidence, String suggestion) {
        return AiFlavorResult.Issue.builder()
                .type(type).severity(severity)
                .evidence(evidence.length() > 60 ? evidence.substring(0, 60) : evidence)
                .suggestion(suggestion).build();
    }

    private static int countOccurrences(String text, String word) {
        int count = 0, idx = 0;
        while ((idx = text.indexOf(word, idx)) != -1) {
            count++;
            idx += word.length();
        }
        return count;
    }

    private static double perKanji(String text, int hits) {
        long cjk = text.chars().filter(c -> c >= '\u4e00' && c <= '\u9fff').count();
        return cjk > 0 ? hits / (cjk / 1000.0) : 0.0;
    }

    private static List<Pattern> compilePatterns(List<String> patterns) {
        List<Pattern> result = new ArrayList<>();
        for (String p : patterns) {
            try {
                result.add(Pattern.compile(p));
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static List<String> asStrList(Object value) {
        if (!(value instanceof List<?> list)) return List.of();
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) result.add(item.toString());
        }
        return result;
    }
}
