package com.example.novel.repository;

import com.example.novel.domain.NovelPipelineStageRun;
import com.example.novel.enums.StageRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PipelineStageRunRepository extends JpaRepository<NovelPipelineStageRun, Long> {
    List<NovelPipelineStageRun> findByPipelineRunIdOrderByCreatedAtAsc(Long pipelineRunId);
    List<NovelPipelineStageRun> findByPipelineRunIdAndChapterNoOrderByCreatedAtAsc(Long pipelineRunId, Integer chapterNo);
    Optional<NovelPipelineStageRun> findFirstByPipelineRunIdAndChapterNoAndStageAndStatusOrderByIdDesc(
            Long pipelineRunId, Integer chapterNo, String stage, StageRunStatus status);
}
