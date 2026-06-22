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
}
