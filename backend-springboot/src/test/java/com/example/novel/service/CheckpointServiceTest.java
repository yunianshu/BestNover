package com.example.novel.service;

import com.example.novel.domain.NovelPipelineStageRun;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckpointServiceTest {

    @Mock
    private PipelineRunService pipelineRunService;

    @InjectMocks
    private CheckpointService checkpointService;

    @Test
    void isStageDone_returnsTrueWhenSuccessfulStageExists() {
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.of(new NovelPipelineStageRun()));

        boolean done = checkpointService.isStageDone(1L, 5, "DRAFT");

        assertThat(done).isTrue();
    }

    @Test
    void isStageDone_returnsFalseWhenNoSuccessfulStage() {
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.empty());

        boolean done = checkpointService.isStageDone(1L, 5, "DRAFT");

        assertThat(done).isFalse();
    }

    @Test
    void shouldSkip_returnsTrueWhenDoneAndNotForced() {
        when(pipelineRunService.lastSuccessfulStage(1L, 5, "DRAFT"))
                .thenReturn(Optional.of(new NovelPipelineStageRun()));

        boolean skip = checkpointService.shouldSkip(1L, 5, "DRAFT", false);

        assertThat(skip).isTrue();
    }

    @Test
    void shouldSkip_returnsFalseWhenForcedAndDoesNotQueryRepo() {
        boolean skip = checkpointService.shouldSkip(1L, 5, "DRAFT", true);

        assertThat(skip).isFalse();
        verify(pipelineRunService, never()).lastSuccessfulStage(1L, 5, "DRAFT");
    }
}
