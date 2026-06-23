package com.example.novel.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 阶段级断点服务。基于 PipelineRunService.lastSuccessfulStage 判断某章某阶段是否已完成,
 * 支持断点续传(重启后跳过已完成阶段)。
 *
 * checkpoint 粒度:每章每阶段(planner_done / outline_approved / draft_done / commit_applied 等)。
 * 具体阶段名由调用方传入(对应 PipelineStage 枚举的 name)。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CheckpointService {

    private final PipelineRunService pipelineRunService;

    /**
     * 判断指定章节的指定阶段是否已成功完成。
     */
    public boolean isStageDone(Long runId, Integer chapterNo, String stage) {
        return pipelineRunService.lastSuccessfulStage(runId, chapterNo, stage).isPresent();
    }

    /**
     * 判断是否应跳过该阶段(已成功且未强制重做)。
     * @param force 强制重做(忽略已有 checkpoint)
     */
    public boolean shouldSkip(Long runId, Integer chapterNo, String stage, boolean force) {
        if (force) {
            return false;
        }
        boolean done = isStageDone(runId, chapterNo, stage);
        if (done) {
            log.info("Checkpoint hit, skipping stage: run={}, chapter={}, stage={}", runId, chapterNo, stage);
        }
        return done;
    }
}
