package com.example.novel.service;

import com.example.novel.domain.ChapterVersion;
import com.example.novel.domain.Project;
import com.example.novel.dto.*;
import com.example.novel.repository.ChapterVersionRepository;
import com.example.novel.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationService {

    private final AiWritingService aiWritingService;
    private final QualityReviewService qualityReviewService;
    private final DeAiReviewService deAiReviewService;
    private final CommitExtractorService commitExtractorService;
    private final ChapterCommitService chapterCommitService;
    private final ProjectRepository projectRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final JobService jobService;
    private final AiWorkerClient aiWorkerClient;
    private final PipelineRunService pipelineRunService;
    private final OutlinerService outlinerService;
    private final BibleService bibleService;
    private final CharacterService characterService;
    private final ForeshadowingAuditService foreshadowingAuditService;
    private final CheckpointService checkpointService;
    private final com.example.novel.config.NovelGateProperties gateProperties;

    private final ConcurrentHashMap<String, AtomicBoolean> stopFlags = new ConcurrentHashMap<>();

    public String startAutomation(AutomationRequest request) {
        String jobId = createAutomationJob(request);
        log.info("Starting automation job {} for project {}", jobId, request.getProjectId());
        // 从 Redis 读 JobService.createJob 同步写入的 pipelineRunId
        Long runId = null;
        try {
            Object rid = jobService.getJob(jobId).get("pipelineRunId");
            if (rid != null) runId = Long.valueOf(rid.toString());
        } catch (Exception e) {
            log.warn("Failed to read pipelineRunId for job {}: {}", jobId, e.getMessage());
        }
        final Long pipelineRunId = runId;
        CompletableFuture.runAsync(() -> runPipeline(jobId, pipelineRunId, request));
        return jobId;
    }

    private String createAutomationJob(AutomationRequest request) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("projectId", request.getProjectId());
        payload.put("contextPackId", request.getContextPackId());
        payload.put("startChapterNo", request.getStartChapterNo());
        payload.put("chapterCount", request.getChapterCount());
        payload.put("mode", request.getMode() != null ? request.getMode() : "draft");
        payload.put("skipReviews", request.getSkipReviews() != null ? request.getSkipReviews() : false);
        payload.put("skipCommit", request.getSkipCommit() != null ? request.getSkipCommit() : false);
        payload.put("outlineOnly", request.getOutlineOnly() != null ? request.getOutlineOnly() : false);
        return jobService.createJob("AUTOMATION", payload);
    }

    /**
     * 伏笔门禁判定:critical>0 或 major>3 视为不通过。
     * HARD 模式(默认)下不通过则标记 job 为 failed 并抛 GateBlock,阻断该章写正文;
     * WARN 模式仅记录日志继续(调试期降级)。
     *
     * 为避免对同一卡点的无限重试,阻断的 job 不会被 checkpoint 标记完成——重启后会
     * 在同一章再次命中门禁,需人工修正 Foreshadowing 状态(回收/废弃)后再跑。
     */
    private void enforceForeshadowGate(String jobId, Long runId, int chapterNo, int chapterCount,
                                       int startChapterNo,
                                       com.example.novel.service.ForeshadowingAuditService.AuditResult audit) {
        if (audit.passed) {
            return;
        }
        if (gateProperties.isForeshadowGateHard()) {
            jobService.setJobStatus(jobId, "failed",
                    "第 " + chapterNo + " 章伏笔门禁未通过(需人工回收/废弃相关伏笔后重跑): " + audit.reason,
                    chapterNo, chapterCount, chapterNo - startChapterNo, chapterNo);
            if (runId != null) {
                pipelineRunService.failRun(runId, "第 " + chapterNo + " 章伏笔门禁未通过: " + audit.reason);
            }
            throw new ForeshadowingGateBlockException(audit.reason);
        } else {
            log.warn("Automation job {}: chapter {} 伏笔门禁 WARN 降级,继续生成: {}",
                    jobId, chapterNo, audit.reason);
            jobService.setJobStatus(jobId, "running",
                    "伏笔门禁警告(降级继续): " + audit.reason,
                    chapterNo, chapterCount, chapterNo - startChapterNo, null);
        }
    }

    /** 门禁硬阻断时抛出,用于让外层 catch 跳过通用的"章节生成失败"覆盖。 */
    static class ForeshadowingGateBlockException extends RuntimeException {
        ForeshadowingGateBlockException(String reason) { super(reason); }
    }

    private void runPipeline(String jobId, Long runId, AutomationRequest request) {
        int startChapterNo = request.getStartChapterNo() != null ? request.getStartChapterNo() : 1;
        int chapterCount = request.getChapterCount() != null ? request.getChapterCount() : 1;
        int endChapterNo = startChapterNo + chapterCount - 1;
        String mode = request.getMode() != null ? request.getMode() : "draft";
        boolean skipReviews = Boolean.TRUE.equals(request.getSkipReviews());
        boolean skipCommit = Boolean.TRUE.equals(request.getSkipCommit());
        boolean outlineOnly = Boolean.TRUE.equals(request.getOutlineOnly());

        int totalChapters = estimateTotalChapters(request.getProjectId());

        jobService.setJobStatus(jobId, "running", "自动化任务开始", null, chapterCount, null, null);

        for (int chapterNo = startChapterNo; chapterNo <= endChapterNo; chapterNo++) {
            // Phase 3: 断点续传——已应用 commit 的章节直接跳过(重启恢复时)
            if (runId != null && checkpointService.isStageDone(runId, chapterNo, "COMMIT_APPLY")) {
                log.info("Automation job {}: chapter {} 已完成(commit_applied checkpoint),跳过", jobId, chapterNo);
                continue;
            }
            if (shouldStop(jobId)) {
                log.info("Automation job {} stopped by user", jobId);
                if (runId != null) pipelineRunService.stopRun(runId);
                jobService.setJobStatus(jobId, "stopped", "任务已停止", chapterNo, chapterCount, chapterNo - startChapterNo, null);
                return;
            }

            // 伏笔回收门禁(写正文前):检测当前章节之前是否有 critical/major dangling 线程已过期
            try {
                com.example.novel.service.ForeshadowingAuditService.AuditResult preAudit =
                        foreshadowingAuditService.audit(request.getProjectId(), chapterNo, totalChapters);
                enforceForeshadowGate(jobId, runId, chapterNo, chapterCount, startChapterNo, preAudit);
            } catch (ForeshadowingGateBlockException e) {
                throw e;
            } catch (Exception e) {
                log.warn("Automation job {}: foreshadowing gate check failed: {}", jobId, e.getMessage());
            }

            int completedChapters = chapterNo - startChapterNo;
            jobService.setJobStatus(jobId, "running", "正在生成第 " + chapterNo + " 章...",
                chapterNo, chapterCount, completedChapters, null);
            log.info("Automation job {}: generating chapter {}", jobId, chapterNo);

            try {
            com.example.novel.domain.NovelOutline outline = null; // 提升到外层 try 作用域,供 outlineOnly 门禁耗尽判定
            // Phase 1A: 写正文前确保本章大纲已过审(多候选赛马)
            try {
                Long outlineStageRunId = runId != null
                        ? pipelineRunService.startStage(runId, request.getProjectId(), chapterNo, "OUTLINE") : null;
                List<com.example.novel.dto.BibleDto.Response> bibles = bibleService.listByProject(request.getProjectId());
                List<com.example.novel.dto.CharacterDto.Response> characters = characterService.listByProject(request.getProjectId());
                String premise = projectRepository.findById(request.getProjectId())
                        .map(p -> p.getStyle() != null ? p.getStyle() : "").orElse("");
                String context = OutlinerService.buildContext(bibles, characters, premise);
                String prevSummaries = outlinerService.buildPrevSummaries(request.getProjectId(), chapterNo);
                outline = outlinerService.ensureChapterOutlineApproved(
                        request.getProjectId(), chapterNo, context, prevSummaries);
                if (outline != null) {
                    log.info("Automation job {}: chapter {} 大纲已就绪 (score={})",
                            jobId, chapterNo, outline.getOverallScore());
                    if (outlineStageRunId != null) {
                        pipelineRunService.completeStage(outlineStageRunId,
                                "{\"outlineId\":" + outline.getId() + ",\"score\":" + outline.getOverallScore() + "}");
                    }
                    // Phase 1B: 伏笔门禁(critical dangling 阻断,major>3 阻断)
                    try {
                        com.example.novel.service.ForeshadowingAuditService.AuditResult audit =
                                foreshadowingAuditService.audit(request.getProjectId(), chapterNo, totalChapters);
                        enforceForeshadowGate(jobId, runId, chapterNo, chapterCount, startChapterNo, audit);
                    } catch (ForeshadowingGateBlockException e) {
                        throw e;
                    } catch (Exception e) {
                        log.warn("Automation job {}: chapter {} 伏笔门禁检查异常(忽略): {}",
                                jobId, chapterNo, e.getMessage());
                    }
                } else if (outlineStageRunId != null) {
                    pipelineRunService.failStage(outlineStageRunId, "大纲生成失败");
                }
            } catch (Exception e) {
                log.warn("Automation job {}: chapter {} 大纲生成异常(继续用 context_pack): {}",
                        jobId, chapterNo, e.getMessage());
            }

            // 纯大纲模式:跳过正文/审稿/commit,仅推进大纲(用于大纲质量端到端验证)
            if (outlineOnly) {
                // 门禁耗尽(赛马轮次跑完仍无大纲过审):判失败而非静默报"完成"(2026-06-26 修复)
                if (outline == null) {
                    log.error("Automation job {}: chapter {} 大纲未过门禁(赛马轮次耗尽),任务失败",
                        jobId, chapterNo);
                    if (runId != null) {
                        pipelineRunService.failRun(runId, "第 " + chapterNo + " 章大纲未过门禁(赛马轮次耗尽)");
                    }
                    jobService.setJobStatus(jobId, "failed",
                        "第 " + chapterNo + " 章大纲未过门禁(赛马轮次耗尽)",
                        chapterNo, chapterCount, chapterNo - startChapterNo, chapterNo);
                    return;
                }
                log.info("Automation job {}: chapter {} outline-only 完成,跳过正文", jobId, chapterNo);
                jobService.setJobStatus(jobId, "running",
                    String.format("第 %d 章大纲完成（%d/%d）", chapterNo, completedChapters + 1, chapterCount),
                    chapterNo, chapterCount, completedChapters + 1, null);
                continue;
            }

            // Phase 0: DRAFT 阶段 stage 记录
            Long draftStageRunId = runId != null
                    ? pipelineRunService.startStage(runId, request.getProjectId(), chapterNo, "DRAFT") : null;

            AiWriteChapterResponse writeResponse = null;
            int maxRetries = 3;
            Exception lastWriteError = null;
            for (int attempt = 0; attempt < maxRetries; attempt++) {
                try {
                    AiWriteChapterRequest writeRequest = new AiWriteChapterRequest();
                    writeRequest.setContextPackId(request.getContextPackId());
                    writeRequest.setChapterNo(chapterNo);
                    writeRequest.setMode(mode);

                    writeResponse = aiWritingService.writeChapter(request.getProjectId(), writeRequest);
                    break;
                } catch (Exception e) {
                    lastWriteError = e;
                    log.warn("Automation job {}: chapter {} write attempt {}/{} failed: {}",
                        jobId, chapterNo, attempt + 1, maxRetries, e.getMessage());
                    if (attempt < maxRetries - 1) {
                        try {
                            Thread.sleep(2000L * (attempt + 1));
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            }
            if (writeResponse == null) {
                if (draftStageRunId != null) pipelineRunService.failStage(draftStageRunId, "章节生成失败,已重试 " + maxRetries + " 次");
                throw new RuntimeException("章节生成失败，已重试 " + maxRetries + " 次", lastWriteError);
            }
            if (draftStageRunId != null) {
                pipelineRunService.completeStage(draftStageRunId,
                    String.format("{\"chapterId\":%d,\"versionId\":%d}",
                            writeResponse.getChapterId(), writeResponse.getVersionId()));
            }
            Long chapterId = writeResponse.getChapterId();
            Long versionId = writeResponse.getVersionId();
            log.info("Automation job {}: chapter {} generated, chapterId={}, versionId={}",
                jobId, chapterNo, chapterId, versionId);

                if (!skipReviews) {
                    // 质量审稿与去 AI 化审稿并行执行
                    QualityReviewRequest qualityRequest = new QualityReviewRequest();
                    qualityRequest.setVersionId(versionId);
                    qualityRequest.setReviewMode("basic");
                    CompletableFuture<QualityReviewResponse> qualityFuture = CompletableFuture.supplyAsync(() ->
                        qualityReviewService.review(chapterId, qualityRequest));

                    DeAiReviewRequest deAiRequest = new DeAiReviewRequest();
                    deAiRequest.setVersionId(versionId);
                    CompletableFuture<DeAiReviewResponse> deAiFuture = CompletableFuture.supplyAsync(() ->
                        deAiReviewService.review(chapterId, deAiRequest));

                    QualityReviewResponse qualityResponse;
                    DeAiReviewResponse deAiResponse;
                    try {
                        qualityResponse = qualityFuture.join();
                        deAiResponse = deAiFuture.join();
                    } catch (Exception e) {
                        log.error("Automation job {}: chapter {} review failed", jobId, chapterNo, e);
                        throw new RuntimeException("审稿失败: " + e.getMessage(), e);
                    }
                    log.info("Automation job {}: reviews done for chapter {}, qualityScore={}, deAiScore={}",
                        jobId, chapterNo, qualityResponse.getScore(), deAiResponse.getAiFlavorScore());
                    updateVersionQualityScore(versionId, qualityResponse.getScore());

                    // 质量检查不通过时，基于审稿意见进行改写（不是重写）
                    String currentContent = getVersionContent(versionId);
                    String feedback = buildRevisionFeedback(qualityResponse, deAiResponse);
                    if (feedback != null && !feedback.isEmpty() && currentContent != null && !currentContent.isEmpty()) {
                        log.info("Automation job {}: revising chapter {} based on review feedback", jobId, chapterNo);
                        String revisionType = needQualityRevision(qualityResponse) ? "quality" : "deai";
                        Map<String, Object> reviseResult = aiWorkerClient.syncReviseChapter(currentContent, feedback, revisionType);
                        String revisedContent = (String) reviseResult.getOrDefault("content", "");
                        if (!revisedContent.isEmpty()) {
                            aiWritingService.handleChapterContentResult(chapterId, versionId, revisedContent);
                            log.info("Automation job {}: chapter {} revised and saved", jobId, chapterNo);
                        }
                    }
                }

                if (!skipCommit) {
                    Long commitStageRunId = runId != null
                            ? pipelineRunService.startStage(runId, request.getProjectId(), chapterNo, "COMMIT_APPLY") : null;
                    com.example.novel.domain.ChapterCommit commit = commitExtractorService.extractCommit(chapterId, versionId);
                    log.info("Automation job {}: commit extracted for chapter {}", jobId, chapterNo);

                    chapterCommitService.applyCommit(commit.getId());
                    if (commitStageRunId != null) {
                        pipelineRunService.completeStage(commitStageRunId, "{\"commitId\":" + commit.getId() + "}");
                    }
                    log.info("Automation job {}: commit applied for chapter {}", jobId, chapterNo);
                }

                jobService.setJobStatus(jobId, "running",
                    String.format("第 %d 章完成（%d/%d）", chapterNo, completedChapters + 1, chapterCount),
                    chapterNo, chapterCount, completedChapters + 1, null);
            } catch (ForeshadowingGateBlockException e) {
                // 门禁阻断已由 enforceForeshadowGate 设置 job/run 状态,不在此重复覆盖
                log.warn("Automation job {}: chapter {} blocked by foreshadowing gate", jobId, chapterNo);
                return;
            } catch (Exception e) {
                log.error("Automation job {}: failed at chapter {}", jobId, chapterNo, e);
                if (runId != null) pipelineRunService.failRun(runId, "第 " + chapterNo + " 章失败: " + e.getMessage());
                jobService.setJobStatus(jobId, "failed",
                    "第 " + chapterNo + " 章失败: " + e.getMessage(),
                    chapterNo, chapterCount, chapterNo - startChapterNo, chapterNo);
                return;
            }
        }

        log.info("Automation job {}: all {} chapters completed", jobId, chapterCount);
        if (runId != null) pipelineRunService.completeRun(runId);
        jobService.setJobStatus(jobId, "success", "自动化任务完成",
            endChapterNo, chapterCount, chapterCount, null);
    }

    private String getVersionContent(Long versionId) {
        return chapterVersionRepository.findById(versionId)
            .map(ChapterVersion::getContent)
            .orElse("");
    }

    private void updateVersionQualityScore(Long versionId, Integer score) {
        if (versionId == null || score == null) {
            return;
        }
        chapterVersionRepository.findById(versionId).ifPresent(version -> {
            version.setQualityScore(ScoreUtils.clampPercentScore(score));
            chapterVersionRepository.save(version);
        });
    }

    private boolean needQualityRevision(QualityReviewResponse response) {
        if (response == null || response.getScore() == null) return false;
        if (response.getScore() < 70) return true;
        if (response.getIssues() != null) {
            return response.getIssues().stream()
                .anyMatch(i -> "critical".equals(i.getSeverity()) || "high".equals(i.getSeverity()));
        }
        return false;
    }

    private boolean needDeAiRevision(DeAiReviewResponse response) {
        if (response == null || response.getAiFlavorScore() == null) return false;
        if (response.getAiFlavorScore() < 70) return true;
        if (response.getIssues() != null) {
            return response.getIssues().stream()
                .anyMatch(i -> "critical".equals(i.getSeverity()) || "high".equals(i.getSeverity()));
        }
        return false;
    }

    private String buildRevisionFeedback(QualityReviewResponse quality, DeAiReviewResponse deAi) {
        StringBuilder sb = new StringBuilder();
        boolean needQuality = needQualityRevision(quality);
        boolean needDeAi = needDeAiRevision(deAi);
        if (!needQuality && !needDeAi) {
            return null;
        }
        if (needQuality) {
            sb.append("【质量审稿】\n得分：").append(quality.getScore()).append("\n");
            sb.append("总结：").append(quality.getSummary() != null ? quality.getSummary() : "").append("\n");
            sb.append("问题：\n");
            for (QualityIssueDto issue : quality.getIssues()) {
                if ("critical".equals(issue.getSeverity()) || "high".equals(issue.getSeverity())) {
                    sb.append("- [").append(issue.getSeverity()).append("] ")
                        .append(issue.getIssueType()).append("：")
                        .append(issue.getDescription() != null ? issue.getDescription() : "").append("；")
                        .append("建议：").append(issue.getSuggestion() != null ? issue.getSuggestion() : "").append("\n");
                }
            }
        }
        if (needDeAi) {
            sb.append("\n【去 AI 化审稿】\n得分：").append(deAi.getAiFlavorScore()).append("\n");
            sb.append("总结：").append(deAi.getSummary() != null ? deAi.getSummary() : "").append("\n");
            sb.append("问题：\n");
            for (AiFlavorIssueDto issue : deAi.getIssues()) {
                if ("critical".equals(issue.getSeverity()) || "high".equals(issue.getSeverity())) {
                    sb.append("- [").append(issue.getSeverity()).append("] ")
                        .append(issue.getIssueType()).append("：")
                        .append(issue.getProblem() != null ? issue.getProblem() : "").append("；")
                        .append("建议：").append(issue.getSuggestion() != null ? issue.getSuggestion() : "").append("\n");
                }
            }
        }
        return sb.toString();
    }

    private int estimateTotalChapters(Long projectId) {
        try {
            Project project = projectRepository.findById(projectId).orElse(null);
            if (project != null && project.getTargetWords() != null && project.getTargetWords() > 0) {
                // 按每章 3000 字估算
                return Math.max(1, (int) (project.getTargetWords() / 3000));
            }
        } catch (Exception e) {
            log.warn("Failed to estimate total chapters: {}", e.getMessage());
        }
        return 100;
    }

    public void stopAutomation(String jobId) {
        stopFlags.computeIfAbsent(jobId, k -> new AtomicBoolean(false)).set(true);
        log.info("Automation job {}: stop requested", jobId);
    }

    private boolean shouldStop(String jobId) {
        AtomicBoolean flag = stopFlags.get(jobId);
        return flag != null && flag.get();
    }
}
