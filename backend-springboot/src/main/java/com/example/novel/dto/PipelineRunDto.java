package com.example.novel.dto;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.enums.PipelineRunStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PipelineRunDto {
    private Long id;
    private Long projectId;
    private String runType;
    private Integer startChapterNo;
    private Integer endChapterNo;
    private PipelineRunStatus status;
    private String configJson;
    private Integer currentChapterNo;
    private String currentStage;
    private Float progress;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;

    public static PipelineRunDto from(NovelPipelineRun run) {
        PipelineRunDto dto = new PipelineRunDto();
        dto.setId(run.getId());
        dto.setProjectId(run.getProjectId());
        dto.setRunType(run.getRunType());
        dto.setStartChapterNo(run.getStartChapterNo());
        dto.setEndChapterNo(run.getEndChapterNo());
        dto.setStatus(run.getStatus());
        dto.setConfigJson(run.getConfigJson());
        dto.setCurrentChapterNo(run.getCurrentChapterNo());
        dto.setCurrentStage(run.getCurrentStage());
        dto.setProgress(run.getProgress());
        dto.setErrorMessage(run.getErrorMessage());
        dto.setStartedAt(run.getStartedAt());
        dto.setFinishedAt(run.getFinishedAt());
        dto.setCreatedAt(run.getCreatedAt());
        return dto;
    }
}
