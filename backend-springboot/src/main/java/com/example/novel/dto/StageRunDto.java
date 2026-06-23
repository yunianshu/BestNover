package com.example.novel.dto;

import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.StageRunStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class StageRunDto {
    private Long id;
    private Long pipelineRunId;
    private Long projectId;
    private Integer chapterNo;
    private String stage;
    private StageRunStatus status;
    private String outputJson;
    private String errorMessage;
    private Integer retryCount;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;

    public static StageRunDto from(NovelPipelineStageRun run) {
        StageRunDto dto = new StageRunDto();
        dto.setId(run.getId());
        dto.setPipelineRunId(run.getPipelineRunId());
        dto.setProjectId(run.getProjectId());
        dto.setChapterNo(run.getChapterNo());
        dto.setStage(run.getStage());
        dto.setStatus(run.getStatus());
        dto.setOutputJson(run.getOutputJson());
        dto.setErrorMessage(run.getErrorMessage());
        dto.setRetryCount(run.getRetryCount());
        dto.setStartedAt(run.getStartedAt());
        dto.setFinishedAt(run.getFinishedAt());
        return dto;
    }
}
