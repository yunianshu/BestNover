package com.example.novel.repository;

import com.example.novel.domain.NovelPipelineRun;
import com.example.novel.enums.PipelineRunStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PipelineRunRepository extends JpaRepository<NovelPipelineRun, Long> {
    List<NovelPipelineRun> findByProjectIdAndStatusIn(Long projectId, List<PipelineRunStatus> statuses);
    List<NovelPipelineRun> findByProjectIdOrderByIdDesc(Long projectId);
}
