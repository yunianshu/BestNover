package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Data
public class AutomationStatusResponse {
    private String jobId;
    private String status;
    private String message;
    private Integer currentChapter;
    private Integer totalChapters;
    private Integer completedChapters;
    private Integer failedChapter;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AutomationStatusResponse from(Map<String, Object> job) {
        AutomationStatusResponse r = new AutomationStatusResponse();
        r.setJobId(getString(job, "id"));
        r.setStatus(getString(job, "status"));
        r.setMessage(getString(job, "progress"));
        r.setCurrentChapter(getInt(job, "currentChapter"));
        r.setTotalChapters(getInt(job, "totalChapters"));
        r.setCompletedChapters(getInt(job, "completedChapters"));
        r.setFailedChapter(getInt(job, "failedChapter"));
        r.setCreatedAt(getDateTime(job, "createdAt"));
        r.setUpdatedAt(getDateTime(job, "updatedAt"));
        return r;
    }

    private static String getString(Map<String, Object> job, String key) {
        Object value = job.get(key);
        return value != null ? value.toString() : null;
    }

    private static Integer getInt(Map<String, Object> job, String key) {
        Object value = job.get(key);
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDateTime getDateTime(Map<String, Object> job, String key) {
        Object value = job.get(key);
        if (value == null) return null;
        if (value instanceof LocalDateTime) return (LocalDateTime) value;
        try {
            return LocalDateTime.parse(value.toString());
        } catch (Exception e) {
            return null;
        }
    }
}
