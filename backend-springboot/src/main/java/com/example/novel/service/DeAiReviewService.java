package com.example.novel.service;

import com.example.novel.domain.AiFlavorIssue;
import com.example.novel.domain.AiFlavorReview;
import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.dto.AiFlavorIssueDto;
import com.example.novel.dto.DeAiReviewRequest;
import com.example.novel.dto.DeAiReviewResponse;
import com.example.novel.enums.IssueSeverity;
import com.example.novel.enums.IssueStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.AiFlavorIssueRepository;
import com.example.novel.repository.AiFlavorReviewRepository;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.ChapterVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeAiReviewService {

    private final AiFlavorIssueRepository aiFlavorIssueRepository;
    private final AiFlavorReviewRepository aiFlavorReviewRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final AiWorkerClient aiWorkerClient;

    @Transactional
    public DeAiReviewResponse review(Long chapterId, DeAiReviewRequest request) {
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

        AiFlavorReview review = new AiFlavorReview();
        review.setProjectId(chapter.getProjectId());
        review.setChapterId(chapterId);
        review.setVersionId(finalVersionId);

        if (aiWorkerClient.isApiKeyAvailable()) {
            Map<String, Object> result = aiWorkerClient.syncDeAiReview(content, "");
            review.setAiFlavorScore(toInt(result.get("aiFlavorScore"), 65));
            Map<String, Object> scores = (Map<String, Object>) result.get("scores");
            if (scores != null) {
                review.setClicheScore(toInt(scores.get("clicheScore"), 60));
                review.setExplanationScore(toInt(scores.get("explanationScore"), 70));
                review.setRhythmScore(toInt(scores.get("rhythmScore"), 65));
                review.setDialogueScore(toInt(scores.get("dialogueScore"), 68));
                review.setEmotionScore(toInt(scores.get("emotionScore"), 62));
            } else {
                setDefaultScores(review);
            }
            review.setSummary((String) result.getOrDefault("summary", "去 AI 化检测完成"));
            review = aiFlavorReviewRepository.save(review);
            List<AiFlavorIssue> issues = parseIssues(review.getId(), (List<Map<String, Object>>) result.get("issues"));
            issues = aiFlavorIssueRepository.saveAll(issues);
            review.setIssues(issues);
        } else {
            setDefaultScores(review);
            review.setSummary("MVP 基础去 AI 化检测完成（未配置 AI API Key，返回示例结果）。");
            review = aiFlavorReviewRepository.save(review);
            List<AiFlavorIssue> issues = createMockIssues(review.getId(), chapter);
            issues = aiFlavorIssueRepository.saveAll(issues);
            review.setIssues(issues);
        }

        // 追加确定性本地 AI 味检测证据（不耗 API）
        try {
            Map<String, Object> localDetect = aiWorkerClient.syncDetectAiFlavor(content);
            Object score = localDetect.get("ai_flavor_score");
            int scaledLocal = -1;
            if (score != null) {
                try {
                    double raw = Double.parseDouble(score.toString());
                    scaledLocal = (int) Math.round(raw * 10);
                    scaledLocal = ScoreUtils.clampPercentScore(scaledLocal, 0);
                    int currentScore = review.getAiFlavorScore() != null ? review.getAiFlavorScore() : 100;
                    // 本地检测为 0-10（越高越自然），换算为 0-100 分制，并取更严格（更低）的分数
                    review.setAiFlavorScore(Math.min(currentScore, scaledLocal));
                } catch (NumberFormatException ignored) {
                }
            }
            String summary = review.getSummary() != null ? review.getSummary() : "";
            if (scaledLocal >= 0) {
                summary += "\n本地确定性 AI 味评分："
                    + String.format(Locale.ROOT, "%.1f", scaledLocal / 10.0)
                    + "/10（换算后 " + scaledLocal + "/100）。";
            } else {
                summary += "\n本地确定性 AI 味评分：" + score + "/10。";
            }
            review.setSummary(summary.strip());
            review = aiFlavorReviewRepository.save(review);
            List<Map<String, Object>> localIssues = (List<Map<String, Object>>) localDetect.get("issues");
            if (localIssues != null && !localIssues.isEmpty()) {
                List<AiFlavorIssue> appended = new ArrayList<>();
                for (Map<String, Object> item : localIssues) {
                    AiFlavorIssue issue = new AiFlavorIssue();
                    issue.setReviewId(review.getId());
                    issue.setIssueType((String) item.get("type"));
                    issue.setSeverity(parseSeverity((String) item.get("severity")));
                    issue.setLocation((String) item.get("paragraph"));
                    issue.setOriginalText((String) item.get("evidence"));
                    issue.setProblem("AI 味检测命中");
                    issue.setSuggestion((String) item.get("suggestion"));
                    issue.setRevisedText("");
                    issue.setStatus(IssueStatus.pending);
                    appended.add(issue);
                }
                aiFlavorIssueRepository.saveAll(appended);
                List<AiFlavorIssue> all = aiFlavorIssueRepository.findByReviewId(review.getId());
                review.setIssues(all);
            }
        } catch (Exception e) {
            log.warn("Local AI flavor detection failed: {}", e.getMessage());
        }

        return toResponse(review);
    }

    @Transactional(readOnly = true)
    public List<DeAiReviewResponse> listByChapter(Long chapterId) {
        return aiFlavorReviewRepository.findByChapterIdOrderByCreatedAtDesc(chapterId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    private void setDefaultScores(AiFlavorReview review) {
        review.setAiFlavorScore(66);
        review.setClicheScore(60);
        review.setExplanationScore(70);
        review.setRhythmScore(68);
        review.setDialogueScore(65);
        review.setEmotionScore(62);
    }

    private List<AiFlavorIssue> parseIssues(Long reviewId, List<Map<String, Object>> issueList) {
        List<AiFlavorIssue> issues = new ArrayList<>();
        if (issueList == null) return issues;
        for (Map<String, Object> item : issueList) {
            AiFlavorIssue issue = new AiFlavorIssue();
            issue.setReviewId(reviewId);
            issue.setIssueType((String) item.get("issueType"));
            issue.setSeverity(parseSeverity((String) item.get("severity")));
            Object location = item.get("location");
            issue.setLocation(location != null ? location.toString() : "");
            issue.setOriginalText((String) item.get("originalText"));
            issue.setProblem((String) item.get("problem"));
            issue.setSuggestion((String) item.get("suggestion"));
            issue.setRevisedText((String) item.get("revisedText"));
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

    private List<AiFlavorIssue> createMockIssues(Long reviewId, Chapter chapter) {
        List<AiFlavorIssue> issues = new ArrayList<>();
        AiFlavorIssue i1 = new AiFlavorIssue();
        i1.setReviewId(reviewId);
        i1.setIssueType("cliche");
        i1.setSeverity(IssueSeverity.medium);
        i1.setLocation("第" + chapter.getChapterNo() + "章开头");
        i1.setOriginalText("他深吸一口气");
        i1.setProblem("常见套话，缺乏画面感。");
        i1.setSuggestion("用具体动作替代，如“他攥紧拳头”");
        i1.setRevisedText("他攥紧拳头。");
        i1.setStatus(IssueStatus.pending);
        issues.add(i1);

        AiFlavorIssue i2 = new AiFlavorIssue();
        i2.setReviewId(reviewId);
        i2.setIssueType("explanation");
        i2.setSeverity(IssueSeverity.low);
        i2.setLocation("心理描写");
        i2.setOriginalText("他感到无比的愤怒");
        i2.setProblem("过度解释情绪。");
        i2.setSuggestion("通过动作和对话展现情绪。");
        i2.setRevisedText("他的指节发白。");
        i2.setStatus(IssueStatus.pending);
        issues.add(i2);
        return issues;
    }

    private int toInt(Object value, int defaultValue) {
        return ScoreUtils.clampPercentScore(value, defaultValue);
    }

    private DeAiReviewResponse toResponse(AiFlavorReview review) {
        DeAiReviewResponse r = new DeAiReviewResponse();
        r.setReviewId(review.getId());
        r.setChapterId(review.getChapterId());
        r.setVersionId(review.getVersionId());
        r.setAiFlavorScore(ScoreUtils.clampPercentScore(review.getAiFlavorScore()));
        r.setClicheScore(ScoreUtils.clampPercentScore(review.getClicheScore()));
        r.setExplanationScore(ScoreUtils.clampPercentScore(review.getExplanationScore()));
        r.setRhythmScore(ScoreUtils.clampPercentScore(review.getRhythmScore()));
        r.setDialogueScore(ScoreUtils.clampPercentScore(review.getDialogueScore()));
        r.setEmotionScore(ScoreUtils.clampPercentScore(review.getEmotionScore()));
        r.setSummary(review.getSummary());
        r.setCreatedAt(review.getCreatedAt());
        List<AiFlavorIssue> issues = review.getIssues();
        if (issues == null || issues.isEmpty()) {
            issues = aiFlavorIssueRepository.findByReviewId(review.getId());
        }
        r.setIssueCount(issues != null ? issues.size() : 0);
        r.setIssues(issues != null ? issues.stream().map(this::toIssueDto).collect(Collectors.toList()) : new ArrayList<>());
        return r;
    }

    private AiFlavorIssueDto toIssueDto(AiFlavorIssue issue) {
        AiFlavorIssueDto dto = new AiFlavorIssueDto();
        dto.setId(issue.getId());
        dto.setIssueType(issue.getIssueType());
        dto.setSeverity(issue.getSeverity() != null ? issue.getSeverity().name() : null);
        dto.setLocation(issue.getLocation());
        dto.setOriginalText(issue.getOriginalText());
        dto.setProblem(issue.getProblem());
        dto.setSuggestion(issue.getSuggestion());
        dto.setRevisedText(issue.getRevisedText());
        dto.setStatus(issue.getStatus() != null ? issue.getStatus().name() : null);
        return dto;
    }
}
