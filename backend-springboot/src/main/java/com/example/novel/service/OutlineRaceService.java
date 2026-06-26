package com.example.novel.service;

import com.example.novel.config.NovelGateProperties;
import com.example.novel.domain.NovelGenerationCandidate;
import com.example.novel.domain.NovelOutline;
import com.example.novel.dto.ParsedOutlineReview;
import com.example.novel.enums.OutlineStatus;
import com.example.novel.repository.GenerationCandidateRepository;
import com.example.novel.repository.OutlineRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * 大纲多候选赛马调度(对应 Node 的 outline_race)。
 *
 * 流程:
 *  1. 同一章并发生成 N 个候选(由调用方提供生成函数)
 *  2. 每个候选立即评分(由调用方提供评分函数)
 *  3. 任一候选达门槛 → 发布为正式 outline,停止其他候选
 *  4. 全部失败 → 取最高分候选的反馈汇总,返回供下一轮注入
 *
 * 这里只做编排与记录,实际的"生成"和"评分"由调用方注入(函数式),
 * 使本服务可单测(注入 mock 函数验证赛马逻辑),不耦合 Worker。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutlineRaceService {

    private final NovelGateProperties gateProperties;
    private final GenerationCandidateRepository candidateRepository;
    private final OutlineRepository outlineRepository;

    /**
     * 执行一轮赛马。
     *
     * @param projectId 项目
     * @param chapterNo 章节
     * @param roundNo 轮次
     * @param feedback 上一轮汇总反馈(可为空)
     * @param generator 候选生成函数:输入 candidateNo,返回(content, parsedOutline)
     * @param reviewer 评分函数:输入 parsedOutline 的 content,返回 ParsedOutlineReview
     * @return RaceResult 含是否通过、发布的 outline(若通过)、本轮最佳反馈
     */
    @Transactional
    public RaceResult runRound(Long projectId, Integer chapterNo, Integer roundNo,
                               String feedback,
                               Function<Integer, GeneratedCandidate> generator,
                               Function<String, ParsedOutlineReview> reviewer) {
        int candidateCount = gateProperties.getOutlineRaceCandidates();
        log.info("OutlineRace 开始: project={}, chapter={}, round={}, candidates={}",
                projectId, chapterNo, roundNo, candidateCount);

        List<NovelGenerationCandidate> savedCandidates = new ArrayList<>();
        ParsedOutlineReview bestReview = null;
        GeneratedCandidate bestCandidate = null;

        for (int candidateNo = 1; candidateNo <= candidateCount; candidateNo++) {
            GeneratedCandidate generated;
            try {
                generated = generator.apply(candidateNo);
            } catch (Exception e) {
                log.warn("OutlineRace 候选 {} 生成失败: {}", candidateNo, e.getMessage());
                continue;
            }
            if (generated == null || generated.getContent() == null) {
                log.warn("OutlineRace 候选 {} 生成返回空", candidateNo);
                continue;
            }

            ParsedOutlineReview review;
            try {
                review = reviewer.apply(generated.getContent());
            } catch (Exception e) {
                log.warn("OutlineRace 候选 {} 评分失败: {}", candidateNo, e.getMessage());
                continue;
            }

            NovelGenerationCandidate candidateRecord = new NovelGenerationCandidate();
            candidateRecord.setProjectId(projectId);
            candidateRecord.setChapterNo(chapterNo);
            candidateRecord.setStage("OUTLINE");
            candidateRecord.setRoundNo(roundNo);
            candidateRecord.setCandidateNo(candidateNo);
            candidateRecord.setContent(generated.getContent());
            candidateRecord.setReviewScore((float) review.getScore());
            candidateRecord.setIsPromoted(false);
            candidateRepository.save(candidateRecord);
            savedCandidates.add(candidateRecord);

            if (bestReview == null || review.getScore() > bestReview.getScore()) {
                bestReview = review;
                bestCandidate = generated;
            }
            // best-of-N:不再达标即停,继续跑完所有候选,最终取最高分达标者(充分利用候选预算)。
            // 仅记录达标,发布逻辑移到循环结束后统一处理。
        }

        // 全部候选跑完:取最高分且达标的发布(best-of-N)
        if (bestReview != null && bestReview.isPassed() && bestReview.isValid() && bestCandidate != null) {
            NovelOutline promoted = bestCandidate.toOutline(projectId, chapterNo);
            promoted.setOverallScore((float) bestReview.getScore());
            promoted.setStatus(OutlineStatus.FINAL);
            outlineRepository.save(promoted);
            // 标记被采纳的候选(按分数匹配最高分候选)
            for (NovelGenerationCandidate c : savedCandidates) {
                if (Math.abs(c.getReviewScore() - bestReview.getScore()) < 0.01f) {
                    c.setIsPromoted(true);
                    candidateRepository.save(c);
                    break;
                }
            }
            log.info("OutlineRace best-of-N 发布最高分候选(score={}),outline id={}",
                    bestReview.getScore(), promoted.getId());
            return RaceResult.passed(promoted, bestReview);
        }

        // 全部失败:返回最高分反馈供下一轮
        if (bestReview == null) {
            return RaceResult.allFailed("所有候选生成或评分均失败");
        }
        return RaceResult.notPassed(bestReview, bestCandidate);
    }

    /** 生成函数返回的候选包装。 */
    public interface GeneratedCandidate {
        String getContent();
        NovelOutline toOutline(Long projectId, Integer chapterNo);
    }

    public record SimpleGeneratedCandidate(String content,
                                           com.example.novel.dto.OutlineParseResult parsed) implements GeneratedCandidate {
        @Override public String getContent() { return content; }
        @Override
        public NovelOutline toOutline(Long projectId, Integer chapterNo) {
            NovelOutline o = new NovelOutline();
            o.setProjectId(projectId);
            o.setChapterNo(chapterNo);
            o.setTitle(parsed().getTitle());
            o.setSummary(parsed().getSummary());
            o.setKeyEvents(toJson(parsed().getKeyEvents()));
            o.setCharactersInvolved(toJson(parsed().getCharactersInvolved()));
            o.setLocation(parsed().getLocation());
            o.setMood(parsed().getMood());
            o.setChapterHook(parsed().getChapterHook());
            o.setForeshadowingField(parsed().getForeshadowingField());
            o.setPowerProgression(parsed().getPowerProgression());
            o.setStoryBeat(parsed().getStoryBeat());
            o.setEmotionalArc(parsed().getEmotionalArc());
            o.setTensionPoints(toJson(parsed().getTensionPoints()));
            o.setChapterGoal(parsed().getChapterGoal());
            o.setPayoffDesign(parsed().getPayoffDesign());
            o.setMainAntagonist(parsed().getMainAntagonist());
            o.setStatus(OutlineStatus.DRAFT);
            return o;
        }
        private static String toJson(String[] arr) {
            if (arr == null) return null;
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(",");
                sb.append("\"").append(arr[i].replace("\"", "\\\"")).append("\"");
            }
            return sb.append("]").toString();
        }
    }

    /** 赛马结果。 */
    @lombok.Data
    @lombok.AllArgsConstructor
    public static class RaceResult {
        private boolean passed;
        private NovelOutline promotedOutline;       // 通过时非空
        private ParsedOutlineReview bestReview;     // 本轮最佳评分
        private GeneratedCandidate bestCandidate;   // 本轮最佳候选(失败时用于汇总反馈)
        private String failureReason;               // 全失败时非空

        public static RaceResult passed(NovelOutline outline, ParsedOutlineReview review) {
            RaceResult r = new RaceResult(true, null, null, null, null);
            r.promotedOutline = outline;
            r.bestReview = review;
            return r;
        }
        public static RaceResult notPassed(ParsedOutlineReview best, GeneratedCandidate cand) {
            RaceResult r = new RaceResult(false, null, null, null, null);
            r.bestReview = best;
            r.bestCandidate = cand;
            return r;
        }
        public static RaceResult allFailed(String reason) {
            RaceResult r = new RaceResult(false, null, null, null, null);
            r.failureReason = reason;
            return r;
        }
        public String getFeedbackForNextRound() {
            if (bestReview != null) return bestReview.getFeedbackSummary();
            return failureReason != null ? failureReason : "";
        }
    }
}
