package com.example.novel.service;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.PipelineRunStatus;
import com.example.novel.enums.StageRunStatus;
import com.example.novel.repository.PipelineRunRepository;
import com.example.novel.repository.PipelineStageRunRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PipelineRunServiceTest {

    @Mock
    private PipelineRunRepository runRepository;
    @Mock
    private PipelineStageRunRepository stageRepository;

    @InjectMocks
    private PipelineRunService service;

    @Test
    void startRun_createsRunWithRunningStatus() {
        NovelPipelineRun saved = new NovelPipelineRun();
        saved.setId(1L);
        when(runRepository.save(any())).thenReturn(saved);

        Long runId = service.startRun(42L, "batch", 1, 10, "{\"key\":\"val\"}");

        ArgumentCaptor<NovelPipelineRun> captor = ArgumentCaptor.forClass(NovelPipelineRun.class);
        verify(runRepository).save(captor.capture());
        NovelPipelineRun captured = captor.getValue();
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getRunType()).isEqualTo("batch");
        assertThat(captured.getStartChapterNo()).isEqualTo(1);
        assertThat(captured.getEndChapterNo()).isEqualTo(10);
        assertThat(captured.getStatus()).isEqualTo(PipelineRunStatus.RUNNING);
        assertThat(captured.getStartedAt()).isNotNull();
        assertThat(runId).isEqualTo(1L);
    }

    @Test
    void startStage_createsStageRunWithRunningStatus() {
        NovelPipelineStageRun saved = new NovelPipelineStageRun();
        saved.setId(100L);
        when(stageRepository.save(any())).thenReturn(saved);

        Long stageRunId = service.startStage(1L, 42L, 5, "DRAFT");

        ArgumentCaptor<NovelPipelineStageRun> captor = ArgumentCaptor.forClass(NovelPipelineStageRun.class);
        verify(stageRepository).save(captor.capture());
        NovelPipelineStageRun captured = captor.getValue();
        assertThat(captured.getPipelineRunId()).isEqualTo(1L);
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getChapterNo()).isEqualTo(5);
        assertThat(captured.getStage()).isEqualTo("DRAFT");
        assertThat(captured.getStatus()).isEqualTo(StageRunStatus.RUNNING);
        assertThat(stageRunId).isEqualTo(100L);
    }

    @Test
    void completeStage_marksSuccessAndUpdatesRunProgress() {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setId(100L);
        stageRun.setPipelineRunId(1L);
        stageRun.setChapterNo(5);
        stageRun.setStage("DRAFT");
        when(stageRepository.findById(100L)).thenReturn(Optional.of(stageRun));
        when(stageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        NovelPipelineRun run = new NovelPipelineRun();
        run.setId(1L);
        when(runRepository.findById(1L)).thenReturn(Optional.of(run));
        when(runRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.completeStage(100L, "{\"score\":8.5}");

        assertThat(stageRun.getStatus()).isEqualTo(StageRunStatus.SUCCESS);
        assertThat(stageRun.getOutputJson()).isEqualTo("{\"score\":8.5}");
        assertThat(stageRun.getFinishedAt()).isNotNull();
        assertThat(run.getCurrentChapterNo()).isEqualTo(5);
        assertThat(run.getCurrentStage()).isEqualTo("DRAFT");
    }

    @Test
    void failStage_marksFailedWithError() {
        NovelPipelineStageRun stageRun = new NovelPipelineStageRun();
        stageRun.setId(100L);
        when(stageRepository.findById(100L)).thenReturn(Optional.of(stageRun));
        when(stageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.failStage(100L, "timeout");

        assertThat(stageRun.getStatus()).isEqualTo(StageRunStatus.FAILED);
        assertThat(stageRun.getErrorMessage()).isEqualTo("timeout");
        assertThat(stageRun.getFinishedAt()).isNotNull();
    }
}
