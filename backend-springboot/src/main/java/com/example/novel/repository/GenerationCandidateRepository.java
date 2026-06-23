package com.example.novel.repository;

import com.example.novel.domain.NovelGenerationCandidate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GenerationCandidateRepository extends JpaRepository<NovelGenerationCandidate, Long> {
    List<NovelGenerationCandidate> findByProjectIdAndChapterNoAndStageAndRoundNoOrderByCandidateNoAsc(
            Long projectId, Integer chapterNo, String stage, Integer roundNo);
}
