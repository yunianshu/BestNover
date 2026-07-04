package com.example.novel.service;

/**
 * Score boundary helpers.
 *
 * 百分制字段限制为 0-100；大纲评分限制为 0-10。
 */
public final class ScoreUtils {

    public static final int DEFAULT_CHAPTER_QUALITY_SCORE = 85;

    private ScoreUtils() {
    }

    public static int clampPercentScore(Object value, int defaultValue) {
        Double score = normalizeScore(value, 100.0);
        if (score == null) {
            return clampInt(defaultValue, 0, 100);
        }
        return clampInt((int) Math.round(score), 0, 100);
    }

    public static Integer clampPercentScore(Integer value) {
        return value == null ? null : clampInt(value, 0, 100);
    }

    public static Float clampOutlineScore(Float value) {
        return value == null ? null : (float) clampDouble(value, 0.0, 10.0);
    }

    public static Double normalizeOutlineScore(Object value) {
        return normalizeScore(value, 10.0);
    }

    /**
     * Normalizes a score into [0, maxScore].
     * Supports plain numbers, "8.5/10", "85/100", and percentages.
     */
    static Double normalizeScore(Object value, double maxScore) {
        if (value == null || maxScore <= 0) {
            return null;
        }
        if (value instanceof Number n) {
            return normalizeFinite(n.doubleValue(), 0.0, maxScore);
        }

        String s = value.toString().trim();
        if (s.isEmpty()) {
            return null;
        }

        try {
            if (s.endsWith("%")) {
                double pct = Double.parseDouble(s.substring(0, s.length() - 1).trim());
                return normalizeFinite(pct / 100.0 * maxScore, 0.0, maxScore);
            }
            if (s.contains("/")) {
                String[] parts = s.split("/", 2);
                double numerator = Double.parseDouble(parts[0].trim());
                double denominator = Double.parseDouble(parts[1].trim());
                if (denominator <= 0) {
                    return null;
                }
                return normalizeFinite(numerator / denominator * maxScore, 0.0, maxScore);
            }
            return normalizeFinite(Double.parseDouble(s), 0.0, maxScore);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static Double normalizeFinite(double value, double min, double max) {
        if (!Double.isFinite(value)) {
            return null;
        }
        return Math.max(min, Math.min(max, value));
    }
}
