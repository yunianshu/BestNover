package com.example.novel.service;

import com.example.novel.config.AiWorkerConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiWorkerClient {

    private final AiWorkerConfig aiWorkerConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = createRestTemplate();

    private static RestTemplate createRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(30_000);
        // Worker 单章含 LLM 重试与字数扩展，最长约 12 分钟；给足 15 分钟余量
        factory.setReadTimeout(900_000);
        RestTemplate rt = new RestTemplate(factory);
        // 确保 Worker 返回的中文按 UTF-8 解码
        rt.getMessageConverters().stream()
            .filter(c -> c instanceof StringHttpMessageConverter)
            .findFirst()
            .ifPresent(c -> ((StringHttpMessageConverter) c).setDefaultCharset(StandardCharsets.UTF_8));
        return rt;
    }

    public boolean isApiKeyAvailable() {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/config";
            ResponseEntity<Map> response = restTemplate.getForEntity(url, Map.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object apiKeySet = response.getBody().get("api_key_set");
                return Boolean.TRUE.equals(apiKeySet);
            }
        } catch (Exception e) {
            log.warn("Failed to check AI Worker API key status: {}", e.getMessage());
        }
        return false;
    }

    public Map<String, Object> syncWriteChapter(String contextPackContent, Integer chapterNo) {
        return post("/sync/write-chapter", Map.of(
            "contextPackContent", contextPackContent != null ? contextPackContent : "",
            "chapterNo", chapterNo != null ? chapterNo : 1
        ));
    }

    public Map<String, Object> syncQualityReview(String content, String context) {
        return post("/sync/quality-review", Map.of(
            "content", content != null ? content : "",
            "context", context != null ? context : ""
        ));
    }

    public Map<String, Object> syncDeAiReview(String content, String styleProfile) {
        return post("/sync/deai-review", Map.of(
            "content", content != null ? content : "",
            "styleProfile", styleProfile != null ? styleProfile : ""
        ));
    }

    public Map<String, Object> syncReviseChapter(String content, String reviewFeedback, String revisionType) {
        return post("/sync/revise-chapter", Map.of(
            "content", content != null ? content : "",
            "reviewFeedback", reviewFeedback != null ? reviewFeedback : "",
            "revisionType", revisionType != null ? revisionType : "quality"
        ));
    }

    public Map<String, Object> syncExtractCommit(String content, Integer chapterNo) {
        return post("/sync/extract-commit", Map.of(
            "content", content != null ? content : "",
            "chapterNo", chapterNo != null ? chapterNo : 1
        ));
    }

    public Map<String, Object> syncDetectAiFlavor(String content) {
        return post("/detect-ai-flavor", Map.of(
            "content", content != null ? content : ""
        ));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> post(String path, Map<String, Object> body) {
        String url = aiWorkerConfig.getBaseUrl() + path;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
        headers.setAcceptCharset(java.util.List.of(StandardCharsets.UTF_8));
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new RuntimeException("AI Worker error " + response.getStatusCode() + ": " + response.getBody());
        }
        return response.getBody();
    }
}
