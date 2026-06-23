package com.example.novel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * 企业微信进度推送服务(Phase 3)。移植自 Node push_notifier.py。
 *
 * 推送统一进度格式(大纲/初稿/字数/审查/终稿/活跃进程/预计剩余)。
 * webhook_url 优先从 novel_project 读取,次用环境变量 NOVEL_WEBHOOK_URL。
 * 不硬编码到通用代码。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WeChatPushService {

    private static final String NOVEL_WEBHOOK_ENV = "NOVEL_WEBHOOK_URL";

    /**
     * 推送进度消息到企业微信。webhook 为空则跳过(无配置时不报错)。
     */
    public void pushProgress(String webhookUrl, String bookTitle, String content) {
        String url = resolveWebhook(webhookUrl);
        if (url == null || url.isBlank()) {
            return; // 无 webhook 配置,静默跳过
        }
        try {
            RestTemplate rt = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            Map<String, Object> body = new HashMap<>();
            body.put("msgtype", "text");
            Map<String, String> text = new HashMap<>();
            text.put("content", content);
            body.put("text", text);
            rt.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
            log.info("企业微信进度推送成功: {}", bookTitle);
        } catch (Exception e) {
            log.warn("企业微信进度推送失败: {}", e.getMessage());
        }
    }

    /** 构建统一进度格式(移植自 Node build_progress_message)。 */
    public static String buildProgressMessage(String bookTitle, int outlineCount, int draftCount,
                                              long totalWords, int reviewCount, int finalCount,
                                              int totalChapters, int activeProcesses) {
        return String.format(
                "📖 《%s》生成进度\n" +
                "━━━━━━━━━━━━━━━━━━━━\n" +
                "📋 大纲: %d/%d 章\n" +
                "✍ 初稿: %d/%d 章\n" +
                "📝 字数: %,d\n" +
                "🔍 审查: %d/%d 章\n" +
                "📤 终稿: %d/%d 章\n" +
                "🤖 活跃进程: %d\n" +
                "━━━━━━━━━━━━━━━━━━━━",
                bookTitle, outlineCount, totalChapters, draftCount, totalChapters,
                totalWords, reviewCount, totalChapters, finalCount, totalChapters, activeProcesses);
    }

    private static String resolveWebhook(String configUrl) {
        if (configUrl != null && !configUrl.isBlank()) {
            return configUrl;
        }
        return System.getenv(NOVEL_WEBHOOK_ENV);
    }
}
