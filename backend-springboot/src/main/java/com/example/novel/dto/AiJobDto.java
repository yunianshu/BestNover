package com.example.novel.dto;

import com.example.novel.domain.NovelAiJob;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AiJobDto {
    private Long id;
    private Long projectId;
    private Long pipelineRunId;
    private Long stageRunId;
    private String jobType;
    private String modelName;
    private String promptCode;
    private String promptVersion;
    private String inputJson;
    private String outputText;
    private String parsedJson;
    private String status;
    private String errorMessage;
    private Integer tokenInput;
    private Integer tokenOutput;
    private BigDecimal costEstimate;
    private Long latencyMs;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public static AiJobDto from(NovelAiJob job) {
        AiJobDto dto = new AiJobDto();
        dto.setId(job.getId());
        dto.setProjectId(job.getProjectId());
        dto.setPipelineRunId(job.getPipelineRunId());
        dto.setStageRunId(job.getStageRunId());
        dto.setJobType(job.getJobType());
        dto.setModelName(job.getModelName());
        dto.setPromptCode(job.getPromptCode());
        dto.setPromptVersion(job.getPromptVersion());
        dto.setInputJson(job.getInputJson());
        dto.setOutputText(job.getOutputText());
        dto.setParsedJson(job.getParsedJson());
        dto.setStatus(job.getStatus() != null ? job.getStatus().name() : null);
        dto.setErrorMessage(job.getErrorMessage());
        dto.setTokenInput(job.getTokenInput());
        dto.setTokenOutput(job.getTokenOutput());
        dto.setCostEstimate(job.getCostEstimate());
        dto.setLatencyMs(job.getLatencyMs());
        dto.setStartedAt(job.getStartedAt());
        dto.setFinishedAt(job.getFinishedAt());
        return dto;
    }
}
