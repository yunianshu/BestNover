package com.example.novel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "ai.worker")
@Data
public class AiWorkerConfig {
    private String baseUrl = "http://localhost:8000";
    private boolean syncFallback = true;
}
