package com.example.novel.controller;

import com.example.novel.domain.ChapterCommit;
import com.example.novel.dto.*;
import com.example.novel.service.AiWritingService;
import com.example.novel.service.ChapterCommitService;
import com.example.novel.service.JobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RestController
@RequiredArgsConstructor
@Slf4j
public class AiWritingController {

    private final AiWritingService aiWritingService;
    private final ChapterCommitService chapterCommitService;
    private final JobService jobService;

    @PostMapping("/api/projects/{projectId}/ai/write-chapter")
    public ResponseEntity<AiWriteChapterResponse> writeChapter(@PathVariable Long projectId, @RequestBody AiWriteChapterRequest request) {
        return ResponseEntity.ok(aiWritingService.writeChapter(projectId, request));
    }

    @PostMapping("/api/projects/{projectId}/ai/extract-commit")
    public ResponseEntity<Map<String, Object>> extractCommit(@PathVariable Long projectId, @RequestBody AiExtractCommitRequest request) {
        var commit = chapterCommitService.extractCommit(projectId, request.getChapterId(), request.getVersionId());
        return ResponseEntity.ok(Map.of(
            "commitId", commit.getId(),
            "status", commit.getStatus() != null ? commit.getStatus().name() : "pending"
        ));
    }

    @PostMapping("/api/projects/{projectId}/ai/apply-commit")
    public ResponseEntity<AiApplyCommitResponse> applyCommit(@PathVariable Long projectId, @RequestBody AiApplyCommitRequest request) {
        return ResponseEntity.ok(chapterCommitService.applyCommit(request.getCommitId()));
    }

    @GetMapping("/api/chapter-commits/{id}")
    public ResponseEntity<ChapterCommit> getCommit(@PathVariable Long id) {
        return ResponseEntity.ok(chapterCommitService.getCommit(id));
    }

    @GetMapping("/api/ai/jobs/{jobId}/stream")
    public SseEmitter streamJob(@PathVariable String jobId) {
        SseEmitter emitter = new SseEmitter(300_000L);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        emitter.onCompletion(executor::shutdown);
        emitter.onTimeout(executor::shutdown);

        executor.scheduleAtFixedRate(() -> {
            try {
                Map<String, Object> job = jobService.getJob(jobId);
                String status = (String) job.getOrDefault("status", "pending");
                String progress = (String) job.getOrDefault("progress", "处理中");
                emitter.send(SseEmitter.event()
                    .name("message")
                    .data(Map.of("type", "step", "status", status, "message", progress)));

                if ("completed".equals(status) || "failed".equals(status)) {
                    emitter.send(SseEmitter.event()
                        .name("message")
                        .data(Map.of("type", "done", "status", status, "payload", job.getOrDefault("result", ""))));
                    emitter.complete();
                }
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 1, TimeUnit.SECONDS);

        return emitter;
    }
}
