package com.example.novel.controller;

import com.example.novel.config.AiWorkerConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final AiWorkerConfig aiWorkerConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    @GetMapping("/ai")
    public ResponseEntity<?> getAiConfig() {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/config";
            Map<String, Object> workerConfig = restTemplate.getForObject(url, Map.class);
            return ResponseEntity.ok(workerConfig);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "无法获取 AI Worker 配置: " + e.getMessage()));
        }
    }

    @GetMapping("/ai/local-models")
    public ResponseEntity<?> getLocalModels() {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/local-models";
            Map<String, Object> models = restTemplate.getForObject(url, Map.class);
            return ResponseEntity.ok(models);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "无法发现本地 AI: " + e.getMessage()));
        }
    }

    @GetMapping("/ai/external-configs")
    public ResponseEntity<?> getExternalConfigs() {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/external-configs";
            Map<String, Object> configs = restTemplate.getForObject(url, Map.class);
            return ResponseEntity.ok(configs);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "无法读取外部 AI 配置: " + e.getMessage()));
        }
    }

    @PostMapping("/ai/apply-external")
    public ResponseEntity<?> applyExternalConfig(@RequestBody ApplyExternalRequest req) {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/apply-external-config";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<ApplyExternalRequest> entity = new HttpEntity<>(req, headers);
            Map<String, Object> workerConfig = restTemplate.postForObject(url, entity, Map.class);
            return ResponseEntity.ok(workerConfig);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "无法应用外部 AI 配置: " + e.getMessage()));
        }
    }

    @PutMapping("/ai")
    public ResponseEntity<?> updateAiConfig(@RequestBody AiConfigRequest req) {
        try {
            String url = aiWorkerConfig.getBaseUrl() + "/config";
            WorkerConfigRequest body = new WorkerConfigRequest();
            body.setProvider(emptyToNull(req.getProvider()));
            body.setApi_key(emptyToNull(req.getApiKey()));
            body.setBase_url(emptyToNull(req.getBaseUrl()));
            body.setModel(emptyToNull(req.getModel()));
            body.setEmbedding_model(emptyToNull(req.getEmbeddingModel()));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<WorkerConfigRequest> entity = new HttpEntity<>(body, headers);
            Map<String, Object> workerConfig = restTemplate.postForObject(url, entity, Map.class);
            return ResponseEntity.ok(workerConfig);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "无法更新 AI Worker 配置: " + e.getMessage()));
        }
    }

    private static String emptyToNull(String value) {
        return value != null && !value.isBlank() ? value : null;
    }

    @Data
    public static class AiConfigRequest {
        private String provider;
        private String apiKey;
        private String baseUrl;
        private String model;
        private String embeddingModel;
    }

    @Data
    public static class WorkerConfigRequest {
        private String provider;
        private String api_key;
        private String base_url;
        private String model;
        private String embedding_model;
    }

    @Data
    public static class ApplyExternalRequest {
        private String source;
    }
}
