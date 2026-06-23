package com.example.novel.repository;

import com.example.novel.domain.NovelAiJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiJobRepository extends JpaRepository<NovelAiJob, Long> {
    List<NovelAiJob> findByPipelineRunIdOrderByCreatedAtAsc(Long pipelineRunId);
    List<NovelAiJob> findByStageRunIdOrderByCreatedAtAsc(Long stageRunId);
}
