package com.example.novel.service;

import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 清除项目下已生成的动态数据（章节、版本、审稿、commit、任务），保留圣经/角色/伏笔等设定。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectCleanupService {

    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final ChapterCommitRepository chapterCommitRepository;
    private final QualityReviewRepository qualityReviewRepository;
    private final AiFlavorReviewRepository aiFlavorReviewRepository;
    private final AiFlavorIssueRepository aiFlavorIssueRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public Map<String, Object> clearGeneratedData(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new NotFoundException("Project not found: " + projectId);
        }

        List<Long> chapterIds = chapterRepository.findByProjectIdOrderByChapterNoAsc(projectId).stream()
            .map(c -> c.getId()).toList();

        int chapters = chapterIds.size();
        int versions = chapterVersionRepository.countByChapterIdIn(chapterIds);
        int commits = chapterCommitRepository.countByChapterIdIn(chapterIds);
        int qualityReviews = qualityReviewRepository.countByChapterIdIn(chapterIds);
        int deaiReviews = aiFlavorReviewRepository.countByChapterIdIn(chapterIds);

        // 先删 issues（依赖 review）
        List<Long> reviewIds = aiFlavorReviewRepository.findByChapterIdIn(chapterIds).stream()
            .map(r -> r.getId()).toList();
        int deaiIssues = aiFlavorIssueRepository.countByReviewIdIn(reviewIds);
        aiFlavorIssueRepository.deleteByReviewIdIn(reviewIds);

        aiFlavorReviewRepository.deleteByChapterIdIn(chapterIds);
        qualityReviewRepository.deleteByChapterIdIn(chapterIds);
        chapterCommitRepository.deleteByChapterIdIn(chapterIds);
        chapterVersionRepository.deleteByChapterIdIn(chapterIds);
        chapterRepository.deleteByProjectId(projectId);

        log.info("Cleared generated data for project {}: chapters={}, versions={}, commits={}, qualityReviews={}, deaiReviews={}, deaiIssues={}",
            projectId, chapters, versions, commits, qualityReviews, deaiReviews, deaiIssues);

        Map<String, Object> result = new HashMap<>();
        result.put("cleared", true);
        result.put("projectId", projectId);
        result.put("chapters", chapters);
        result.put("versions", versions);
        result.put("commits", commits);
        result.put("qualityReviews", qualityReviews);
        result.put("deaiReviews", deaiReviews);
        result.put("deaiIssues", deaiIssues);
        return result;
    }
}
