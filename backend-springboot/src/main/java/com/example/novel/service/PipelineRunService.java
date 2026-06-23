package com.example.novel.service;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.PipelineRunStatus;
import com.example.novel.enums.StageRunStatus;
import com.example.novel.repository.PipelineRunRepository;
import com.example.novel.repository.PipelineStageRunRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 流水线运行编排服务。管理 pipeline_run(顶层运行实例)和 stage_run(阶段执行明细)的生命周期。
 *
 * 职责:
 *  - startRun/completeRun/failRun/stopRun: 顶层运行实例的状态流转
 *  - startStage/completeStage/failStage: 每章每阶段的执行记录
 *  - lastSuccessfulStage: 断点续传查询(配合 CheckpointService)
 *
 * 持久化到 novel_pipeline_run / novel_pipeline_stage_run 表,
 * 与 Redis 的 JobService(实时队列)互补:Redis 作队列,本服务作审计与恢复底座。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PipelineRunService {

    private final PipelineRunRepository runRepository;
    private final PipelineStageRunRepository stageRepository;

    @Transactional
    public Long startRun(Long projectId, String runType, Integer startChapterNo,
                         Integer endChapterNo, String configJson) {
        NovelPipelineRun run = new NovelPipelineRun();
        run.setProjectId(projectId);
        run.setRunType(runType);
        run.setStartChapterNo(startChapterNo);
        run.setEndChapterNo(endChapterNo);
        run.setStatus(PipelineRunStatus.RUNNING);
        run.setConfigJson(configJson);
        run.setStartedAt(LocalDateTime.now());
        run.setProgress(0.0f);
        run = runRepository.save(run);
        log.info("PipelineRun started: id={}, project={}, type={}", run.getId(), projectId, runType);
        return run.getId();
    }

    @Transactional
    public Long startStage(Long pipelineRunId, Long projectId, Integer chapterNo, String stage) {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setPipelineRunId(pipelineRunId);
        stageRun.setProjectId(projectId);
        stageRun.setChapterNo(chapterNo);
        stageRun.setStage(stage);
        stageRun.setStatus(StageRunStatus.RUNNING);
        stageRun.setStartedAt(LocalDateTime.now());
        stageRun = stageRepository.save(stageRun);
        log.info("StageRun started: id={}, run={}, chapter={}, stage={}",
                stageRun.getId(), pipelineRunId, chapterNo, stage);
        return stageRun.getId();
    }

    @Transactional
    public void completeStage(Long stageRunId, String outputJson) {
        NovelPipelineStageRun stageRun = stageRepository.findById(stageRunId)
                .orElseThrow(() -> new IllegalArgumentException("StageRun not found: " + stageRunId));
        stageRun.setStatus(StageRunStatus.SUCCESS);
        stageRun.setOutputJson(outputJson);
        stageRun.setFinishedAt(LocalDateTime.now());
        stageRepository.save(stageRun);

        // 同步更新 pipeline_run 进度
        runRepository.findById(stageRun.getPipelineRunId()).ifPresent(run -> {
            if (stageRun.getChapterNo() != null) {
                run.setCurrentChapterNo(stageRun.getChapterNo());
            }
            run.setCurrentStage(stageRun.getStage());
            runRepository.save(run);
        });
        log.info("StageRun completed: id={}, stage={}", stageRunId, stageRun.getStage());
    }

    @Transactional
    public void failStage(Long stageRunId, String errorMessage) {
        NovelPipelineStageRun stageRun = stageRepository.findById(stageRunId)
                .orElseThrow(() -> new IllegalArgumentException("StageRun not found: " + stageRunId));
        stageRun.setStatus(StageRunStatus.FAILED);
        stageRun.setErrorMessage(errorMessage);
        stageRun.setFinishedAt(LocalDateTime.now());
        stageRepository.save(stageRun);
        log.warn("StageRun failed: id={}, stage={}, error={}", stageRunId, stageRun.getStage(), errorMessage);
    }

    /**
     * 标记 run 成功。用 ifPresent(而非 orElseThrow)是有意为之:run 可能因并发或
     * 外部干预已不存在,此时静默忽略比抛异常更符合"运维底座容错"的定位。
     * 对比之下,stage 级方法用 orElseThrow,因为 stage 由本服务创建,缺失意味着 bug。
     */
    @Transactional
    public void completeRun(Long runId) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.SUCCESS);
            run.setProgress(1.0f);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.info("PipelineRun completed: id={}", runId);
        });
    }

    @Transactional
    public void failRun(Long runId, String errorMessage) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.FAILED);
            run.setErrorMessage(errorMessage);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.error("PipelineRun failed: id={}, error={}", runId, errorMessage);
        });
    }

    @Transactional
    public void stopRun(Long runId) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setStatus(PipelineRunStatus.STOPPED);
            run.setFinishedAt(LocalDateTime.now());
            runRepository.save(run);
            log.info("PipelineRun stopped: id={}", runId);
        });
    }

    @Transactional(readOnly = true)
    public Optional<NovelPipelineRun> getRun(Long runId) {
        return runRepository.findById(runId);
    }

    /**
     * 断点续传查询:返回某章某阶段最近一次成功的 stage_run(用于判断是否已完成)。
     * 配合 CheckpointService.shouldSkip 实现重启后跳过已完成阶段。
     */
    @Transactional(readOnly = true)
    public Optional<NovelPipelineStageRun> lastSuccessfulStage(Long runId, Integer chapterNo, String stage) {
        return stageRepository.findFirstByPipelineRunIdAndChapterNoAndStageAndStatusOrderByIdDesc(
                runId, chapterNo, stage, StageRunStatus.SUCCESS);
    }
}
