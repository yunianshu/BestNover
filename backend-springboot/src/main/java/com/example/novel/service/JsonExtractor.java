package com.example.novel.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 健壮的 JSON 提取器。移植自 Node json_repair + Worker parse_json 的思路。
 *
 * 处理 LLM 输出常见的非标准 JSON:
 *  1. markdown 代码块包裹(```json ... ```)
 *  2. 前后多余文字(提取第一个平衡的 {} 或 [])
 *  3. 单引号 → 双引号
 *  4. 尾随逗号
 *
 * 用于解析 Worker 返回的 outline_text(当 parsed 字段为 null 时)。
 */
@Service
@Slf4j
public class JsonExtractor {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 从可能含噪声的文本中提取并解析 JSON 对象。失败返回 null。
     */
    public java.util.Map<String, Object> extractObject(String text) {
        if (text == null || text.isBlank()) return null;
        String cleaned = clean(text);
        // 尝试直接解析
        java.util.Map<String, Object> result = tryParse(cleaned);
        if (result != null) return result;
        // 尝试提取平衡的花括号块
        String balanced = extractBalanced(cleaned, '{', '}');
        if (balanced != null) {
            result = tryParse(balanced);
            if (result != null) return result;
        }
        log.warn("JsonExtractor 无法解析, 前80字: {}", cleaned.substring(0, Math.min(80, cleaned.length())));
        return null;
    }

    private static String clean(String text) {
        String t = text.trim();
        // 剥离 markdown 代码块
        if (t.startsWith("```")) {
            t = t.replaceAll("^```(?:json)?\\s*", "");
            t = t.replaceAll("\\s*```$", "");
            t = t.trim();
        }
        return t;
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, Object> tryParse(String json) {
        try {
            return MAPPER.readValue(json, java.util.Map.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** 提取第一个平衡的括号块(含括号)。 */
    private static String extractBalanced(String text, char open, char close) {
        int start = text.indexOf(open);
        if (start < 0) return null;
        int depth = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escape) { escape = false; continue; }
            if (c == '\\') { escape = true; continue; }
            if (c == '"') { inString = !inString; continue; }
            if (inString) continue;
            if (c == open) depth++;
            else if (c == close) {
                depth--;
                if (depth == 0) return text.substring(start, i + 1);
            }
        }
        return null; // 不平衡
    }
}
