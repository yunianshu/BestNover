package com.example.novel.service;

import com.example.novel.domain.NovelAiJob;
import com.example.novel.enums.AiJobStatus;
import com.example.novel.repository.AiJobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiJobRecorderTest {

    @Mock
    private AiJobRepository repository;

    @InjectMocks
    private AiJobRecorder recorder;

    @Test
    void start_createsRunningJobRecord() {
        NovelAiJob saved = new NovelAiJob();
        saved.setId(1L);
        when(repository.save(any())).thenReturn(saved);

        AiJobRecorder.Handle handle = recorder.start(
                42L, 1L, 100L, "GENERATE_OUTLINE", "gpt-4", "outline.v1", "abc123", "{\"ch\":1}");

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        NovelAiJob captured = captor.getValue();
        assertThat(captured.getProjectId()).isEqualTo(42L);
        assertThat(captured.getPipelineRunId()).isEqualTo(1L);
        assertThat(captured.getStageRunId()).isEqualTo(100L);
        assertThat(captured.getJobType()).isEqualTo("GENERATE_OUTLINE");
        assertThat(captured.getModelName()).isEqualTo("gpt-4");
        assertThat(captured.getPromptCode()).isEqualTo("outline.v1");
        assertThat(captured.getPromptVersion()).isEqualTo("abc123");
        assertThat(captured.getStatus()).isEqualTo(AiJobStatus.RUNNING);
        assertThat(handle.getJobId()).isEqualTo(1L);
    }

    @Test
    void succeed_marksJobSuccessWithOutput() {
        NovelAiJob existing = new NovelAiJob();
        existing.setId(1L);
        existing.setStatus(AiJobStatus.RUNNING);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        recorder.succeed(1L, "raw output", "{\"parsed\":true}", 100, 200, 0.005, 1500L);

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        NovelAiJob captured = captor.getValue();
        assertThat(captured.getStatus()).isEqualTo(AiJobStatus.SUCCESS);
        assertThat(captured.getOutputText()).isEqualTo("raw output");
        assertThat(captured.getParsedJson()).isEqualTo("{\"parsed\":true}");
        assertThat(captured.getTokenInput()).isEqualTo(100);
        assertThat(captured.getTokenOutput()).isEqualTo(200);
        assertThat(captured.getCostEstimate().doubleValue()).isEqualTo(0.005);
        assertThat(captured.getLatencyMs()).isEqualTo(1500L);
        assertThat(captured.getFinishedAt()).isNotNull();
    }

    @Test
    void fail_marksJobFailedWithError() {
        NovelAiJob existing = new NovelAiJob();
        existing.setId(1L);
        existing.setStatus(AiJobStatus.RUNNING);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        recorder.fail(1L, "timeout");

        ArgumentCaptor<NovelAiJob> captor = ArgumentCaptor.forClass(NovelAiJob.class);
        verify(repository).save(captor.capture());
        NovelAiJob captured = captor.getValue();
        assertThat(captured.getStatus()).isEqualTo(AiJobStatus.FAILED);
        assertThat(captured.getErrorMessage()).isEqualTo("timeout");
        assertThat(captured.getFinishedAt()).isNotNull();
    }
}
