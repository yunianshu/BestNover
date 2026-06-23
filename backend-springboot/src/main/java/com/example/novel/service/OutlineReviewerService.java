package com.example.novel.service;

import com.example.novel.domain.NovelOutlineReview;
import com.example.novel.dto.ParsedOutlineReview;
import com.example.novel.repository.OutlineReviewRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 大纲审查报告落库与查询服务(Phase 1A)。
 *
 * 注意:实际的 LLM 审查调用在 OutlinerService(经 AiWorkerClient.syncReviewOutline +
 * OutlineReviewParser)。本服务负责把 ParsedOutlineReview 持久化到 novel_outline_review,
 * 以及提供历史查询。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutlineReviewerService {

    private final OutlineReviewRepository outlineReviewRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public NovelOutlineReview saveReview(Long projectId, Integer chapterNo, Long outlineId,
                                          Integer roundNo, Integer candidateNo,
                                          ParsedOutlineReview parsed) {
        NovelOutlineReview review = new NovelOutlineReview();
        review.setProjectId(projectId);
        review.setOutlineId(outlineId);
        review.setChapterNo(chapterNo);
        review.setRoundNo(roundNo);
        review.setCandidateNo(candidateNo);
        review.setOverallScore((float) parsed.getScore());
        review.setVerdict(parsed.getVerdict());
        review.setWeaknesses(toJsonSilently(parsed.getWeaknesses()));
        review.setSuggestions(toJsonSilently(parsed.getSuggestions()));
        // 审查原文(含 summary/strengths 等)存入 localAnalysis,便于排查
        review.setLocalAnalysis(parsed.getRaw() != null ? toJsonSilently(parsed.getRaw()) : null);
        return outlineReviewRepository.save(review);
    }

    @Transactional(readOnly = true)
    public List<NovelOutlineReview> listReviews(Long projectId, Integer chapterNo) {
        return outlineReviewRepository.findByProjectIdAndChapterNoOrderByCreatedAtDesc(projectId, chapterNo);
    }

    private String toJsonSilently(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("JSON 序列化失败: {}", e.getMessage());
            return null;
        }
    }
}
