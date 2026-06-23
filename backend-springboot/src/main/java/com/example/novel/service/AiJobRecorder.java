package com.example.novel.service;

import com.example.novel.domain.NovelAiJob;
import com.example.novel.enums.AiJobStatus;
import com.example.novel.repository.AiJobRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * LLM 调用记录器。每次调用 Worker 前后包装,自动持久化到 novel_ai_job。
 *
 * 用法:
 *   AiJobRecorder.Handle h = recorder.start(projectId, runId, stageRunId,
 *       type, model, promptCode, promptVersion, inputJson);
 *   try {
 *       String output = workerClient.callLlm(...);
 *       Object parsed = parse(output);
 *       recorder.succeed(h.getJobId(), output, toJson(parsed),
 *           tokensIn, tokensOut, cost, latencyMs);
 *   } catch (Exception e) {
 *       recorder.fail(h.getJobId(), e.getMessage());
 *       throw e;
 *   }
 *
 * output_text 字段保留原始 LLM 输出,是排查 JSON 解析失败的金钥匙。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiJobRecorder {

    private final AiJobRepository repository;

    @Transactional
    public Handle start(Long projectId, Long pipelineRunId, Long stageRunId,
                        String jobType, String modelName, String promptCode,
                        String promptVersion, String inputJson) {
        NovelAiJob job = new NovelAiJob();
        job.setProjectId(projectId);
        job.setPipelineRunId(pipelineRunId);
        job.setStageRunId(stageRunId);
        job.setJobType(jobType);
        job.setModelName(modelName);
        job.setPromptCode(promptCode);
        job.setPromptVersion(promptVersion);
        job.setInputJson(inputJson);
        job.setStatus(AiJobStatus.RUNNING);
        job.setStartedAt(LocalDateTime.now());
        job = repository.save(job);
        return new Handle(job.getId());
    }

    @Transactional
    public void succeed(Long jobId, String outputText, String parsedJson,
                        Integer tokenInput, Integer tokenOutput,
                        double costEstimate, long latencyMs) {
        NovelAiJob job = repository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("AiJob not found: " + jobId));
        job.setStatus(AiJobStatus.SUCCESS);
        job.setOutputText(outputText);
        job.setParsedJson(parsedJson);
        job.setTokenInput(tokenInput);
        job.setTokenOutput(tokenOutput);
        job.setCostEstimate(BigDecimal.valueOf(costEstimate));
        job.setLatencyMs(latencyMs);
        job.setFinishedAt(LocalDateTime.now());
        repository.save(job);
    }

    @Transactional
    public void fail(Long jobId, String errorMessage) {
        NovelAiJob job = repository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("AiJob not found: " + jobId));
        job.setStatus(AiJobStatus.FAILED);
        job.setErrorMessage(errorMessage);
        job.setFinishedAt(LocalDateTime.now());
        repository.save(job);
    }

    @Getter
    @AllArgsConstructor
    public static class Handle {
        private final Long jobId;
    }
}
