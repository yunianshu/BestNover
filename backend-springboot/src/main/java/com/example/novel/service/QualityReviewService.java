package com.example.novel.service;

import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.domain.QualityIssue;
import com.example.novel.domain.QualityReview;
import com.example.novel.dto.QualityIssueDto;
import com.example.novel.dto.QualityReviewRequest;
import com.example.novel.dto.QualityReviewResponse;
import com.example.novel.enums.IssueSeverity;
import com.example.novel.enums.IssueStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.ChapterVersionRepository;
import com.example.novel.repository.QualityIssueRepository;
import com.example.novel.repository.QualityReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QualityReviewService {

    private final QualityReviewRepository qualityReviewRepository;
    private final QualityIssueRepository qualityIssueRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final AiWorkerClient aiWorkerClient;

    @Transactional
    public QualityReviewResponse review(Long chapterId, QualityReviewRequest request) {
        Chapter chapter = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NotFoundException("Chapter not found: " + chapterId));
        Long versionId = request.getVersionId();
        if (versionId == null) {
            versionId = chapterVersionRepository.findFirstByChapterIdOrderByVersionNoDesc(chapterId)
                .map(ChapterVersion::getId).orElse(null);
        }
        final Long finalVersionId = versionId;

        ChapterVersion version = versionId != null
            ? chapterVersionRepository.findById(versionId).orElse(null)
            : null;
        String content = version != null ? version.getContent() : "";

        QualityReview review = new QualityReview();
        review.setProjectId(chapter.getProjectId());
        review.setChapterId(chapterId);
        review.setVersionId(finalVersionId);
        review.setReviewType(request.getReviewMode() != null ? request.getReviewMode() : "basic");

        if (aiWorkerClient.isApiKeyAvailable()) {
            Map<String, Object> result = aiWorkerClient.syncQualityReview(content, "");
            review.setScore(toInt(result.get("score"), 70));
            review.setSummary((String) result.getOrDefault("summary", "质量审稿完成"));
            review = qualityReviewRepository.save(review);
            List<QualityIssue> issues = parseIssues(review.getId(), (List<Map<String, Object>>) result.get("issues"));
            issues = qualityIssueRepository.saveAll(issues);
            review.setIssues(issues);
        } else {
            review.setScore(78);
            review.setSummary("MVP 基础质量检查完成（未配置 AI API Key，返回示例结果）。");
            review = qualityReviewRepository.save(review);
            List<QualityIssue> issues = createMockIssues(review.getId(), chapter);
            issues = qualityIssueRepository.saveAll(issues);
            review.setIssues(issues);
        }

        return toResponse(review);
    }

    @Transactional(readOnly = true)
    public List<QualityReviewResponse> listByChapter(Long chapterId) {
        return qualityReviewRepository.findByChapterIdOrderByCreatedAtDesc(chapterId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    private List<QualityIssue> parseIssues(Long reviewId, List<Map<String, Object>> issueList) {
        List<QualityIssue> issues = new ArrayList<>();
        if (issueList == null) return issues;
        for (Map<String, Object> item : issueList) {
            QualityIssue issue = new QualityIssue();
            issue.setReviewId(reviewId);
            issue.setIssueType((String) item.get("issueType"));
            issue.setSeverity(parseSeverity((String) item.get("severity")));
            Object location = item.get("location");
            issue.setLocation(location != null ? location.toString() : "");
            issue.setDescription((String) item.get("description"));
            issue.setSuggestion((String) item.get("suggestion"));
            issue.setStatus(IssueStatus.pending);
            issues.add(issue);
        }
        return issues;
    }

    private IssueSeverity parseSeverity(String severity) {
        if (severity == null) return IssueSeverity.low;
        try {
            return IssueSeverity.valueOf(severity);
        } catch (IllegalArgumentException e) {
            return IssueSeverity.low;
        }
    }

    private List<QualityIssue> createMockIssues(Long reviewId, Chapter chapter) {
        List<QualityIssue> issues = new ArrayList<>();
        QualityIssue i1 = new QualityIssue();
        i1.setReviewId(reviewId);
        i1.setIssueType("plot_progression");
        i1.setSeverity(IssueSeverity.medium);
        i1.setLocation("第" + chapter.getChapterNo() + "章");
        i1.setDescription("剧情推进尚可，但冲突张力可再加强。");
        i1.setSuggestion("增加一个意外转折或阻力。");
        i1.setStatus(IssueStatus.pending);
        issues.add(i1);

        QualityIssue i2 = new QualityIssue();
        i2.setReviewId(reviewId);
        i2.setIssueType("character_motivation");
        i2.setSeverity(IssueSeverity.low);
        i2.setLocation("主角行动");
        i2.setDescription("人物行为动机基本合理。");
        i2.setSuggestion("可在内心独白中补充动机。");
        i2.setStatus(IssueStatus.pending);
        issues.add(i2);
        return issues;
    }

    private int toInt(Object value, int defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private QualityReviewResponse toResponse(QualityReview review) {
        QualityReviewResponse r = new QualityReviewResponse();
        r.setReviewId(review.getId());
        r.setChapterId(review.getChapterId());
        r.setVersionId(review.getVersionId());
        r.setReviewType(review.getReviewType());
        r.setScore(review.getScore());
        r.setSummary(review.getSummary());
        r.setCreatedAt(review.getCreatedAt());
        List<QualityIssue> issues = review.getIssues();
        if (issues == null || issues.isEmpty()) {
            issues = qualityIssueRepository.findByReviewId(review.getId());
        }
        r.setIssueCount(issues != null ? issues.size() : 0);
        r.setIssues(issues != null ? issues.stream().map(this::toIssueDto).collect(Collectors.toList()) : new ArrayList<>());
        return r;
    }

    private QualityIssueDto toIssueDto(QualityIssue issue) {
        QualityIssueDto dto = new QualityIssueDto();
        dto.setId(issue.getId());
        dto.setIssueType(issue.getIssueType());
        dto.setSeverity(issue.getSeverity() != null ? issue.getSeverity().name() : null);
        dto.setLocation(issue.getLocation());
        dto.setDescription(issue.getDescription());
        dto.setSuggestion(issue.getSuggestion());
        dto.setStatus(issue.getStatus() != null ? issue.getStatus().name() : null);
        return dto;
    }
}
