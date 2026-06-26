package com.example.novel.service;

import com.example.novel.config.NovelGateProperties;
import com.example.novel.dto.ParsedOutlineReview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 大纲审查结果解析器。把 Worker 返回的审查 JSON 解析为 ParsedOutlineReview,
 * 并对照门槛判定是否通过。
 *
 * 移植自 Node reviewer 的 _parse_score / _single_item_list 逻辑:
 *  - 支持 "8.5/10" 字符串
 *  - 缺失/非法分数标记为 invalid
 *  - 失败时汇总 weaknesses/suggestions 作反馈
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutlineReviewParser {

    private final NovelGateProperties gateProperties;

    public ParsedOutlineReview parse(Map<String, Object> raw) {
        if (raw == null) {
            return ParsedOutlineReview.invalid("审查响应为 null");
        }

        Double score = parseScore(raw.get("overall_score"));
        if (score == null) {
            return ParsedOutlineReview.invalid("overall_score 缺失或非法: " + raw.get("overall_score"));
        }

        double passScore = gateProperties.getOutlinePassScore();
        String verdict = str(raw.get("verdict"));
        // 通过判定:分数达标 AND verdict 不是"需重写/需修改"。
        // 此前只看分数,reviewer 给"需修改+8.5分"的矛盾组合也会放行,拉低实际质量。
        boolean passed = score >= passScore && !isModifyVerdict(verdict);
        String summary = str(raw.get("summary"));
        List<String> weaknesses = strList(raw.get("weaknesses"));
        List<String> suggestions = strList(raw.get("suggestions"));

        // 失败时汇总反馈(取前 3 条),供下一轮赛马注入 prompt
        String feedback = "";
        if (!passed) {
            StringBuilder sb = new StringBuilder();
            if (!weaknesses.isEmpty()) {
                sb.append("主要问题:").append(String.join("; ", weaknesses)).append("。");
            }
            if (!suggestions.isEmpty()) {
                sb.append("修改建议:").append(String.join("; ", suggestions)).append("。");
            }
            feedback = sb.toString();
        }

        return ParsedOutlineReview.builder()
                .valid(true)
                .passed(passed)
                .score(score)
                .verdict(verdict)
                .summary(summary)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .feedbackSummary(feedback)
                .raw(raw)
                .build();
    }

    /**
     * 判定 verdict 是否表示"需要修改/重写"(与分数达标互斥)。
     * reviewer 偶尔给出"需修改 + 高分"的矛盾组合,此时不应放行。
     */
    private static boolean isModifyVerdict(String verdict) {
        if (verdict == null) return false;
        String v = verdict.trim();
        String low = verdict.toLowerCase(java.util.Locale.ROOT);
        return v.contains("重写") || v.contains("修改") || v.contains("不合格")
                || low.contains("reject") || low.contains("major revision");
    }

    private static Double parseScore(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return (d >= 0 && d <= 10) ? d : null;
        }
        String s = value.toString().trim();
        // 处理 "8.5/10" 格式
        if (s.contains("/")) {
            s = s.split("/")[0].trim();
        }
        try {
            double d = Double.parseDouble(s);
            return (d >= 0 && d <= 10) ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    @SuppressWarnings("unchecked")
    private static List<String> strList(Object value) {
        if (!(value instanceof List<?> list)) return Collections.emptyList();
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null && !item.toString().trim().isEmpty()) {
                result.add(item.toString().trim());
            }
        }
        return result;
    }
}
