package com.example.novel.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobService {

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;
    private final PipelineRunService pipelineRunService;

    private static final String JOB_KEY_PREFIX = "novel:jobs:";
    private static final String JOB_QUEUE = "novel:jobs:queue";

    public String createJob(String type, Map<String, Object> payload) {
        String jobId = UUID.randomUUID().toString();
        Map<String, String> job = new HashMap<>();
        job.put("id", jobId);
        job.put("type", type);
        job.put("status", "pending");
        job.put("progress", "等待处理");
        try {
            job.put("payload", objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException e) {
            job.put("payload", "{}");
        }
        job.put("result", "");
        job.put("error", "");
        String now = LocalDateTime.now().toString();
        job.put("createdAt", now);
        job.put("updatedAt", now);

        String key = JOB_KEY_PREFIX + jobId;
        redisTemplate.opsForHash().putAll(key, job);
        redisTemplate.opsForList().leftPush(JOB_QUEUE, jobId);

        // Phase 0: 同步建 pipeline_run 持久化记录(与 Redis 队列互补)
        try {
            Object pid = payload.get("projectId");
            Long projectId = pid instanceof Number n ? n.longValue()
                    : pid != null ? Long.valueOf(pid.toString()) : null;
            if (projectId != null) {
                Integer startNo = payload.get("startChapterNo") instanceof Number s ? s.intValue() : null;
                Integer count = payload.get("chapterCount") instanceof Number c ? c.intValue() : null;
                Integer endNo = count != null && startNo != null ? startNo + count - 1 : startNo;
                Long runId = pipelineRunService.startRun(projectId, type, startNo, endNo, null);
                redisTemplate.opsForHash().put(key, "pipelineRunId", String.valueOf(runId));
            }
        } catch (Exception e) {
            log.warn("Failed to create pipeline_run for job {}: {}", jobId, e.getMessage());
        }

        log.info("Created job {} type {}", jobId, type);
        return jobId;
    }

    public void updateJobStatus(String jobId, String status, String progress) {
        String key = JOB_KEY_PREFIX + jobId;
        if (Boolean.FALSE.equals(redisTemplate.hasKey(key))) return;
        redisTemplate.opsForHash().put(key, "status", status);
        if (progress != null) redisTemplate.opsForHash().put(key, "progress", progress);
        redisTemplate.opsForHash().put(key, "updatedAt", LocalDateTime.now().toString());
    }

    public void setJobStatus(String jobId, String status, String message,
                             Integer currentChapter, Integer totalChapters,
                             Integer completedChapters, Integer failedChapter) {
        String key = JOB_KEY_PREFIX + jobId;
        if (Boolean.FALSE.equals(redisTemplate.hasKey(key))) return;
        redisTemplate.opsForHash().put(key, "status", status);
        if (message != null) redisTemplate.opsForHash().put(key, "progress", message);
        if (currentChapter != null) redisTemplate.opsForHash().put(key, "currentChapter", String.valueOf(currentChapter));
        if (totalChapters != null) redisTemplate.opsForHash().put(key, "totalChapters", String.valueOf(totalChapters));
        if (completedChapters != null) redisTemplate.opsForHash().put(key, "completedChapters", String.valueOf(completedChapters));
        if (failedChapter != null) redisTemplate.opsForHash().put(key, "failedChapter", String.valueOf(failedChapter));
        redisTemplate.opsForHash().put(key, "updatedAt", LocalDateTime.now().toString());
    }

    public Map<String, Object> getJobStatus(String jobId) {
        return getJob(jobId);
    }

    public void completeJob(String jobId, String resultType, Object result) {
        String key = JOB_KEY_PREFIX + jobId;
        try {
            redisTemplate.opsForHash().put(key, "status", "completed");
            redisTemplate.opsForHash().put(key, "progress", "完成");
            redisTemplate.opsForHash().put(key, "resultType", resultType);
            redisTemplate.opsForHash().put(key, "result", objectMapper.writeValueAsString(result));
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize job result", e);
            redisTemplate.opsForHash().put(key, "error", e.getMessage());
        }
    }

    public void failJob(String jobId, String error) {
        String key = JOB_KEY_PREFIX + jobId;
        redisTemplate.opsForHash().put(key, "status", "failed");
        redisTemplate.opsForHash().put(key, "error", error);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getJob(String jobId) {
        String key = JOB_KEY_PREFIX + jobId;
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        Map<String, Object> result = new HashMap<>();
        entries.forEach((k, v) -> result.put(String.valueOf(k), v));
        return result;
    }

    public String popJob() {
        return redisTemplate.opsForList().rightPop(JOB_QUEUE);
    }

    public ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    public int markRunningJobsAsInterrupted() {
        int count = 0;
        try {
            var keys = redisTemplate.keys(JOB_KEY_PREFIX + "*");
            if (keys == null) return count;
            for (String key : keys) {
                Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
                if (entries == null || entries.isEmpty()) continue;
                String type = String.valueOf(entries.getOrDefault("type", ""));
                String status = String.valueOf(entries.getOrDefault("status", ""));
                if ("AUTOMATION".equals(type) && "running".equals(status)) {
                    redisTemplate.opsForHash().put(key, "status", "failed");
                    redisTemplate.opsForHash().put(key, "error", "Backend 重启导致任务中断");
                    redisTemplate.opsForHash().put(key, "updatedAt", LocalDateTime.now().toString());
                    count++;
                }
            }
            log.info("Marked {} running automation jobs as failed due to backend restart", count);
        } catch (Exception e) {
            log.error("Failed to mark running jobs as interrupted", e);
        }
        return count;
    }

    public java.util.List<Map<String, Object>> listRunningAutomationJobs() {
        java.util.List<Map<String, Object>> result = new java.util.ArrayList<>();
        try {
            var keys = redisTemplate.keys(JOB_KEY_PREFIX + "*");
            if (keys == null) return result;
            // 后端启动时已通过 markRunningJobsAsInterrupted 清理僵尸任务，
            // 此处窗口放宽到 30 分钟，避免单章生成耗时过长导致被误判为僵尸。
            java.time.LocalDateTime windowStart = java.time.LocalDateTime.now().minusMinutes(30);
            for (String key : keys) {
                Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
                if (entries == null || entries.isEmpty()) continue;
                String type = String.valueOf(entries.getOrDefault("type", ""));
                String status = String.valueOf(entries.getOrDefault("status", ""));
                if ("AUTOMATION".equals(type) && "running".equals(status)) {
                    String updatedAt = String.valueOf(entries.getOrDefault("updatedAt", ""));
                    try {
                        java.time.LocalDateTime dt = java.time.LocalDateTime.parse(updatedAt);
                        if (dt.isBefore(windowStart)) continue;
                    } catch (Exception ignored) {
                    }
                    Map<String, Object> job = new HashMap<>();
                    entries.forEach((k, v) -> job.put(String.valueOf(k), v));
                    result.add(job);
                }
            }
        } catch (Exception e) {
            log.error("Failed to list running automation jobs", e);
        }
        return result;
    }
}
