package com.example.novel.service;

import com.example.novel.config.AiWorkerConfig;
import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.domain.ContextPack;
import com.example.novel.dto.AiWriteChapterRequest;
import com.example.novel.dto.AiWriteChapterResponse;
import com.example.novel.enums.ChapterStatus;
import com.example.novel.enums.ChapterVersionType;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.ChapterVersionRepository;
import com.example.novel.repository.ContextPackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiWritingService {

    private final ContextPackRepository contextPackRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final ChapterService chapterService;
    private final JobService jobService;
    private final AiWorkerConfig aiWorkerConfig;
    private final AiWorkerClient aiWorkerClient;
    private final ContextPackService contextPackService;

    @Transactional
    public AiWriteChapterResponse writeChapter(Long projectId, AiWriteChapterRequest request) {
        ContextPack pack;
        if (request.getContextPackId() != null) {
            pack = contextPackRepository.findById(request.getContextPackId())
                .orElseThrow(() -> new NotFoundException("ContextPack not found: " + request.getContextPackId()));
        } else {
            // 自动化逐章生成未预置 contextPack(发现#14, 2026-06-26):创建并持久化一个,
            // 供异步路径 pack.id 使用;内容随后由 buildFreshContent 实时重建。
            pack = new ContextPack();
            pack.setProjectId(projectId);
            pack.setChapterNo(request.getChapterNo());
            pack.setContent("");
            pack = contextPackRepository.save(pack);
        }

        Integer chapterNo = request.getChapterNo() != null ? request.getChapterNo() : pack.getChapterNo();

        Chapter chapter = findOrCreateChapter(projectId, chapterNo);
        // 修复连贯性缺陷(发现#11)：pack.content 是章节创建时的快照，逐章复用会失去
        // 前章正文/角色状态/伏笔当前态。每章写作前实时重建含真实跨章信号的上下文。
        try {
            String fresh = contextPackService.buildFreshContent(projectId, chapterNo);
            pack.setContent(fresh);
        } catch (Exception e) {
            log.warn("buildFreshContent failed for project {} chapter {}, falling back to pack snapshot: {}",
                projectId, chapterNo, e.getMessage());
        }
        return writeOrQueueChapter(projectId, chapter, pack, chapterNo, request.getMode());
    }

    private Chapter findOrCreateChapter(Long projectId, Integer chapterNo) {
        return chapterRepository.findByProjectIdAndChapterNo(projectId, chapterNo)
            .orElseGet(() -> {
                Chapter c = new Chapter();
                c.setProjectId(projectId);
                c.setChapterNo(chapterNo);
                c.setTitle("第" + chapterNo + "章");
                c.setContent("");
                c.setStatus(ChapterStatus.draft);
                try {
                    return chapterRepository.save(c);
                } catch (DataIntegrityViolationException e) {
                    // 并发场景下另一请求已创建，重新查找
                    log.warn("Concurrent chapter creation for project {} chapter {}, retrying find", projectId, chapterNo);
                    return chapterRepository.findByProjectIdAndChapterNo(projectId, chapterNo)
                        .orElseThrow(() -> new RuntimeException("Failed to find or create chapter " + chapterNo, e));
                }
            });
    }

    private AiWriteChapterResponse writeOrQueueChapter(Long projectId, Chapter chapter, ContextPack pack, Integer chapterNo, String mode) {
        // 同步模式：直接调用 AI Worker 同步接口
        if (aiWorkerConfig.isSyncFallback()) {
            if (!aiWorkerClient.isApiKeyAvailable()) {
                throw new RuntimeException("AI Worker API Key 不可用或 Worker 无法访问，拒绝生成占位章节");
            }
            Map<String, Object> result = aiWorkerClient.syncWriteChapter(pack.getContent(), chapterNo);
            String content = (String) result.getOrDefault("content", "");
            String plan = (String) result.getOrDefault("plan", "AI 初稿生成");
            ChapterVersion version = chapterService.saveVersion(chapter.getId(), content, plan, ChapterVersionType.draft.name());
            initializeDefaultQualityScore(version);
            chapter.setContent(content);
            chapter.setWordCount(ChapterService.countWords(content));
            chapter.setStatus(ChapterStatus.draft);
            chapterRepository.save(chapter);

            AiWriteChapterResponse response = new AiWriteChapterResponse();
            response.setChapterId(chapter.getId());
            response.setVersionId(version.getId());
            response.setStatus("draft_created");
            return response;
        }

        // 异步：创建 Redis job 等待 Worker 处理
        Map<String, Object> payload = new HashMap<>();
        payload.put("projectId", projectId);
        payload.put("contextPackId", pack.getId());
        payload.put("chapterId", chapter.getId());
        payload.put("chapterNo", chapterNo);
        payload.put("mode", mode);
        String jobId = jobService.createJob("GENERATE_CHAPTER_CONTENT", payload);

        ChapterVersion version = chapterService.saveVersion(chapter.getId(), "", "AI 生成中", ChapterVersionType.draft.name());
        initializeDefaultQualityScore(version);

        AiWriteChapterResponse response = new AiWriteChapterResponse();
        response.setChapterId(chapter.getId());
        response.setVersionId(version.getId());
        response.setStatus("job_created");
        response.setJobId(jobId);
        return response;
    }

    @Transactional
    public void handleChapterContentResult(Long chapterId, Long versionId, String content) {
        Chapter chapter = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NotFoundException("Chapter not found: " + chapterId));
        java.util.Optional<ChapterVersion> versionOpt = chapterVersionRepository.findById(versionId);
        if (versionOpt.isPresent()) {
            ChapterVersion version = versionOpt.get();
            version.setContent(content);
            chapterVersionRepository.save(version);
        }
        chapter.setContent(content);
        chapter.setWordCount(ChapterService.countWords(content));
        chapter.setStatus(ChapterStatus.draft);
        chapterRepository.save(chapter);
    }

    private void initializeDefaultQualityScore(ChapterVersion version) {
        if (version == null || version.getQualityScore() != null) {
            return;
        }
        version.setQualityScore(ScoreUtils.DEFAULT_CHAPTER_QUALITY_SCORE);
        chapterVersionRepository.save(version);
    }

}
