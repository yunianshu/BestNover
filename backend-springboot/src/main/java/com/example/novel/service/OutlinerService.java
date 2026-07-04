package com.example.novel.service;

import com.example.novel.config.NovelGateProperties;
import com.example.novel.domain.NovelOutline;
import com.example.novel.dto.BibleDto;
import com.example.novel.dto.CharacterDto;
import com.example.novel.dto.OutlineParseResult;
import com.example.novel.dto.ParsedOutlineReview;
import com.example.novel.enums.OutlineStatus;
import com.example.novel.repository.OutlineRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 大纲生成编排服务(Phase 1A)。
 *
 * 职责:
 *  1. 装配上下文(bible + character + 前序大纲摘要)
 *  2. 调 OutlineRaceService 跑多候选赛马(N 候选生成 + 评分)
 *  3. 多轮重试(失败取最高分反馈注入下一轮)
 *  4. 通过后落盘为 FINAL 状态 outline
 *
 * 生成函数/评分函数通过 lambda 注入 OutlineRaceService,使赛马逻辑可单测。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutlinerService {

    private final OutlineRepository outlineRepository;
    private final OutlineRaceService outlineRaceService;
    private final OutlineStructureValidator structureValidator;
    private final CultivationValidator cultivationValidator;
    private final OutlineReviewParser reviewParser;
    private final NovelGateProperties gateProperties;
    private final AiWorkerClient aiWorkerClient;
    private final JsonExtractor jsonExtractor;
    private final ForeshadowingOutlineSyncService foreshadowingSyncService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 确保某章大纲已过审(FINAL 状态),否则生成。多轮赛马直到通过或耗尽轮次。
     * @return 通过的 outline,或 null(耗尽轮次仍未通过)
     */
    /** 列出项目的 FINAL 大纲(按章号升序),供前端展示与进度统计。 */
    public List<NovelOutline> listFinalOutlines(Long projectId) {
        return outlineRepository.findByProjectIdAndStatusOrderByIdAsc(projectId, OutlineStatus.FINAL);
    }

    @Transactional
    public NovelOutline ensureChapterOutlineApproved(Long projectId, Integer chapterNo,
                                                     String context, String prevSummaries) {
        // 已有 FINAL 大纲则直接返回(断点续传)
        NovelOutline existing = outlineRepository
                .findFirstByProjectIdAndChapterNoAndStatusOrderByIdDesc(projectId, chapterNo, OutlineStatus.FINAL)
                .orElse(null);
        if (existing != null) {
            return existing;
        }
        NovelOutline generated = generateWithRaces(projectId, chapterNo, context, prevSummaries);
        // Phase 1B: 发布 FINAL 大纲后,同步伏笔到台账
        if (generated != null) {
            try {
                foreshadowingSyncService.syncFromOutline(generated);
            } catch (Exception e) {
                log.warn("大纲 {} 伏笔同步异常(忽略): {}", generated.getId(), e.getMessage());
            }
        }
        return generated;
    }

    private NovelOutline generateWithRaces(Long projectId, Integer chapterNo,
                                           String context, String prevSummaries) {
        int maxRounds = gateProperties.getMaxOutlineRounds();
        String feedback = "";

        for (int round = 1; round <= maxRounds; round++) {
            log.info("Outliner 章节 {} 第 {} 轮赛马开始", chapterNo, round);
            final String ctx = context;
            final String prev = prevSummaries;
            final String fb = feedback;

            OutlineRaceService.RaceResult result = outlineRaceService.runRound(
                    projectId, chapterNo, round, fb,
                    // 生成函数
                    candidateNo -> generateSingleCandidate(projectId, ctx, chapterNo, prev, fb),
                    // 评分函数
                    outlineContent -> reviewSingleCandidate(ctx, outlineContent));

            if (result.isPassed() && result.getPromotedOutline() != null) {
                log.info("Outliner 章节 {} 第 {} 轮通过, score={}",
                        chapterNo, round, result.getBestReview().getScore());
                return result.getPromotedOutline();
            }
            // 未通过,汇总反馈进入下一轮
            feedback = result.getFeedbackForNextRound();
            log.info("Outliner 章节 {} 第 {} 轮未通过, 反馈: {}",
                    chapterNo, round, feedback);
        }

        log.warn("Outliner 章节 {} 耗尽 {} 轮仍未通过门禁", chapterNo, maxRounds);
        return null;
    }

    /** 生成单个候选:调 Worker → 解析 → 本地结构校验。校验失败返回 null。 */
    @SuppressWarnings("unchecked")
    private OutlineRaceService.GeneratedCandidate generateSingleCandidate(
            Long projectId, String context, Integer chapterNo, String prevSummaries, String feedback) {
        try {
            Integer totalChapters = parseTotalChaptersFromContext(context);
            Integer volumeLen = parseVolumeLenFromContext(context);
            Map<String, Object> resp = aiWorkerClient.syncGenerateOutline(
                    context, chapterNo, prevSummaries, feedback, totalChapters, volumeLen);
            String outlineText = (String) resp.getOrDefault("outline_text", "");
            Object parsed = resp.get("parsed");
            java.util.Map<String, Object> parsedMap = null;
            if (parsed instanceof Map) {
                parsedMap = (Map<String, Object>) parsed;
            } else {
                // Worker parsed 为 null,用健壮的 JsonExtractor 从 outline_text 恢复
                parsedMap = jsonExtractor.extractObject(outlineText);
            }
            if (parsedMap == null) {
                log.warn("候选生成: outline_text 解析失败(JsonExtractor 也无法恢复)");
                return null;
            }
            OutlineParseResult outline = mapToParseResult(parsedMap);
            // 阶段4:把 chapterNo/totalChapters 传给校验器,启用 story_beat 位置硬校验
            OutlineParseResult.ValidationResult validation = structureValidator.validate(
                    outline, chapterNo != null ? chapterNo : 0, totalChapters != null ? totalChapters : 0,
                    volumeLen != null ? volumeLen : 0);
            if (!validation.isValid()) {
                log.warn("候选生成: 本地结构校验失败: {}", validation.getErrors());
                return null;
            }
            // 境界软校验(2026-06-26):仅提示,不丢弃候选。凡人阶段 power_progression 常含"修为/突破"
            // 但无境界名(主角尚无境界),硬丢弃会误杀+可能整章全候选被拒→死循环。
            // 真正的境界单调硬校验在 ChapterCommitService.applyCommit(可查前值)。
            OutlineParseResult.ValidationResult cult = cultivationValidator.validate(outline, projectId);
            if (!cult.isValid()) {
                log.warn("候选生成: 境界校验提示(不丢弃,留待 commit 期硬校验): {}", cult.getErrors());
            }
            return new OutlineRaceService.SimpleGeneratedCandidate(outlineText, outline);
        } catch (Exception e) {
            log.warn("候选生成异常: {}", e.getMessage());
            return null;
        }
    }

    /** 评分单个候选:调 Worker 审查 → 解析评分。 */
    private ParsedOutlineReview reviewSingleCandidate(String context, String outlineContent) {
        try {
            Map<String, Object> resp = aiWorkerClient.syncReviewOutline(
                    context, outlineContent, gateProperties.getOutlinePassScore());
            return reviewParser.parse(resp);
        } catch (Exception e) {
            log.warn("候选评分异常: {}", e.getMessage());
            return ParsedOutlineReview.invalid("评分调用失败: " + e.getMessage());
        }
    }

    /** 装配上下文:世界观 + 角色 + premise(由调用方提供 premise)。 */
    public static String buildContext(List<BibleDto.Response> bibles,
                                      List<CharacterDto.Response> characters,
                                      String premise) {
        StringBuilder sb = new StringBuilder();
        if (premise != null && !premise.isBlank()) {
            sb.append("## 故事设定\n").append(premise).append("\n\n");
        }
        if (bibles != null && !bibles.isEmpty()) {
            sb.append("## 世界观/规则\n");
            for (BibleDto.Response b : bibles) {
                sb.append("- ").append(b.getSectionType()).append(": ")
                        .append(truncate(b.getContent(), 300)).append("\n");
            }
            sb.append("\n");
        }
        if (characters != null && !characters.isEmpty()) {
            sb.append("## 角色设定\n");
            for (CharacterDto.Response c : characters) {
                sb.append("- ").append(c.getName()).append("(").append(c.getRoleType()).append("): ")
                        .append(truncate(c.getPersonality(), 100)).append("; 动机:")
                        .append(truncate(c.getMotivation(), 100)).append("\n");
            }
        }
        return sb.toString();
    }

    /** 装配前序大纲摘要(最近 3 章)。 */
    public String buildPrevSummaries(Long projectId, Integer currentChapterNo) {
        int from = Math.max(1, currentChapterNo - 3);
        return outlineRepository.findByProjectIdAndStatusOrderByIdAsc(projectId, OutlineStatus.FINAL)
                .stream()
                .filter(o -> o.getChapterNo() != null && o.getChapterNo() >= from && o.getChapterNo() < currentChapterNo)
                .sorted(java.util.Comparator.comparingInt(NovelOutline::getChapterNo))
                .map(o -> "第" + o.getChapterNo() + "章: " + truncate(o.getSummary(), 200))
                .collect(Collectors.joining("\n"));
    }

    @SuppressWarnings("unchecked")
    private static OutlineParseResult mapToParseResult(Map<String, Object> m) {
        return OutlineParseResult.builder()
                .title(str(m.get("title")))
                .summary(str(m.get("summary")))
                .keyEvents(strArray(m.get("key_events")))
                .charactersInvolved(strArray(m.get("characters_involved")))
                .location(str(m.get("location")))
                .mood(str(m.get("mood")))
                .chapterHook(str(m.get("chapter_hook")))
                .foreshadowingField(str(m.get("foreshadowing_field")))
                .powerProgression(str(m.get("power_progression")))
                .storyBeat(str(m.get("story_beat")))
                .emotionalArc(str(m.get("emotional_arc")))
                .tensionPoints(strArray(m.get("tension_points")))
                .chapterGoal(str(m.get("chapter_goal")))
                .payoffDesign(str(m.get("payoff_design")))
                .mainAntagonist(str(m.get("main_antagonist")))
                .build();
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }

    @SuppressWarnings("unchecked")
    private static String[] strArray(Object o) {
        if (o instanceof List<?> list) {
            return list.stream().map(String::valueOf).toArray(String[]::new);
        }
        return null;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }

    /** 从上下文包中解析全书总章数(总纲里通常含"全书20章"等表述),用于节奏分布。
     *  匹配优先级:"全书NN章" > "NN章总纲" > "共NN章" > 缺省 null。 */
    private Integer parseTotalChaptersFromContext(String context) {
        if (context == null || context.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("全书\\s*(\\d{1,5})\\s*章|(\\d{1,5})\\s*章总纲|共\\s*(\\d{1,5})\\s*章")
                .matcher(context);
        if (m.find()) {
            for (int i = 1; i <= 3; i++) {
                if (m.group(i) != null) {
                    try { return Integer.parseInt(m.group(i)); } catch (NumberFormatException ignore) {}
                }
            }
        }
        return null;
    }

    /** 从上下文解析"每卷N章"(卷长),用于节拍按卷循环。匹配"每卷200章 / 卷长200"。 */
    private Integer parseVolumeLenFromContext(String context) {
        if (context == null || context.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("每卷\\s*(\\d{1,5})\\s*章|卷长\\s*(\\d{1,5})")
                .matcher(context);
        if (m.find()) {
            for (int i = 1; i <= 2; i++) {
                if (m.group(i) != null) {
                    try { return Integer.parseInt(m.group(i)); } catch (NumberFormatException ignore) {}
                }
            }
        }
        return null;
    }
}
