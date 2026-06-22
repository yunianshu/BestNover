package com.example.novel.controller;

import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterCommit;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.domain.ContextPackItem;
import com.example.novel.domain.Embedding;
import com.example.novel.dto.ChapterDto;
import com.example.novel.dto.ChapterVersionDto;
import com.example.novel.dto.ContextPackResponse;
import com.example.novel.dto.JobResultRequest;
import com.example.novel.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
@Slf4j
public class InternalController {

    private final ContextPackService contextPackService;
    private final AiWritingService aiWritingService;
    private final ChapterCommitService chapterCommitService;
    private final ChapterService chapterService;
    private final ChapterVersionService chapterVersionService;
    private final EmbeddingService embeddingService;
    private final JobService jobService;
    private final ObjectMapper objectMapper;

    @GetMapping("/context-packs/{id}")
    public ResponseEntity<ContextPackResponse> getContextPack(@PathVariable Long id) {
        return ResponseEntity.ok(contextPackService.get(id));
    }

    @PutMapping("/context-packs/{id}")
    public ResponseEntity<Void> updateContextPack(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        contextPackService.updateContent(id, payload);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/context-packs/{id}/items")
    public ResponseEntity<Void> createContextPackItems(@PathVariable Long id, @RequestBody List<ContextPackItem> items) {
        contextPackService.saveItems(id, items);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/chapters/{id}")
    public ResponseEntity<ChapterDto.Response> getChapter(@PathVariable Long id) {
        return ResponseEntity.ok(chapterService.get(id));
    }

    @PutMapping("/chapters/{id}")
    public ResponseEntity<ChapterDto.Response> updateChapter(@PathVariable Long id, @RequestBody ChapterDto.UpdateRequest req) {
        return ResponseEntity.ok(chapterService.update(id, req));
    }

    @GetMapping("/chapter-versions/{id}")
    public ResponseEntity<ChapterVersionDto.Response> getChapterVersion(@PathVariable Long id) {
        return ResponseEntity.ok(chapterVersionService.get(id));
    }

    @PutMapping("/chapter-versions/{id}")
    public ResponseEntity<ChapterVersionDto.Response> updateChapterVersion(@PathVariable Long id, @RequestBody ChapterVersionDto.UpdateRequest req) {
        return ResponseEntity.ok(chapterVersionService.update(id, req));
    }

    @PostMapping("/chapter-commits")
    public ResponseEntity<Map<String, Object>> createChapterCommit(@RequestBody Map<String, Object> payload) {
        Long projectId = Long.valueOf(payload.get("projectId").toString());
        Long chapterId = Long.valueOf(payload.get("chapterId").toString());
        Long versionId = payload.get("versionId") != null ? Long.valueOf(payload.get("versionId").toString()) : null;

        ChapterCommit commit = new ChapterCommit();
        commit.setProjectId(projectId);
        commit.setChapterId(chapterId);
        commit.setVersionId(versionId);
        if (payload.get("commitJson") != null) {
            try {
                commit.setCommitJson(objectMapper.writeValueAsString(payload.get("commitJson")));
            } catch (Exception e) {
                commit.setCommitJson(objectMapper.valueToTree(payload.get("commitJson")).toString());
            }
        } else {
            commit.setCommitJson("{}");
        }
        commit.setStatus(com.example.novel.enums.CommitStatus.pending);
        ChapterCommit saved = chapterCommitService.save(commit);
        return ResponseEntity.ok(Map.of("id", saved.getId(), "status", saved.getStatus().name()));
    }

    @PostMapping("/embeddings")
    public ResponseEntity<Embedding> createEmbedding(@RequestBody Map<String, Object> payload) {
        Long projectId = payload.get("projectId") != null ? Long.valueOf(payload.get("projectId").toString()) : null;
        String targetType = payload.get("targetType") != null ? payload.get("targetType").toString() : "chapter";
        Long targetId = payload.get("targetId") != null ? Long.valueOf(payload.get("targetId").toString()) : null;
        Long chapterId = payload.get("chapterId") != null ? Long.valueOf(payload.get("chapterId").toString()) : targetId;
        String chunkText = payload.get("chunkText") != null ? payload.get("chunkText").toString() : "";
        String metadata = payload.get("metadata") != null ? payload.get("metadata").toString() : "{}";

        float[] vector = null;
        if (payload.get("embedding") instanceof java.util.List<?> list) {
            vector = new float[list.size()];
            for (int i = 0; i < list.size(); i++) {
                vector[i] = ((Number) list.get(i)).floatValue();
            }
        }

        if (projectId == null || chapterId == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(embeddingService.saveEmbedding(projectId, targetType, chapterId, chunkText, vector, metadata));
    }

    @PostMapping("/jobs/{jobId}/result")
    public ResponseEntity<Void> jobResult(@PathVariable String jobId, @RequestBody JobResultRequest request) {
        log.info("Received job result for {} status {}", jobId, request.getStatus());
        if ("failed".equals(request.getStatus())) {
            jobService.failJob(jobId, request.getError());
            return ResponseEntity.ok().build();
        }

        try {
            String resultType = request.getResultType();
            if ("chapter_content".equals(resultType)) {
                Map<String, Object> payload = objectMapper.convertValue(request.getPayload(), Map.class);
                Long chapterId = Long.valueOf(payload.get("chapterId").toString());
                Long versionId = Long.valueOf(payload.get("versionId").toString());
                String content = (String) payload.get("content");
                aiWritingService.handleChapterContentResult(chapterId, versionId, content);
            } else if ("chapter_commit".equals(resultType)) {
                Map<String, Object> payload = objectMapper.convertValue(request.getPayload(), Map.class);
                Long commitId = Long.valueOf(payload.get("commitId").toString());
                Object commitData = payload.get("commitJson") != null ? payload.get("commitJson") : payload.get("commit");
                String commitJson = objectMapper.writeValueAsString(commitData);
                chapterCommitService.saveCommitJson(commitId, commitJson);
            }
            jobService.completeJob(jobId, resultType, request.getPayload());
        } catch (Exception e) {
            log.error("Failed to process job result", e);
            jobService.failJob(jobId, e.getMessage());
        }
        return ResponseEntity.ok().build();
    }
}
