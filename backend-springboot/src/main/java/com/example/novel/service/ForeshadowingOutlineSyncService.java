package com.example.novel.service;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.domain.NovelOutline;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.repository.ForeshadowingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 大纲伏笔同步服务(Phase 1B)。
 *
 * 当大纲发布为 FINAL 后,解析其 foreshadowing_field 的 [埋]/[收] 标记,
 * 同步到 novel_foreshadowing 表(人工主数据)。这让伏笔台账能从大纲流自动积累。
 *
 * 强约定(移植自 Node):
 *   埋设:[埋]伏笔描述(F001)
 *   回收:[收]F001 回收说明
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ForeshadowingOutlineSyncService {

    private final ForeshadowingRepository foreshadowingRepository;

    private static final Pattern PLANT_RE = Pattern.compile("\\[埋\\](.*?)\\(?\\s*(F\\d{3,})\\s*\\)?", Pattern.DOTALL);
    private static final Pattern RESOLVE_RE = Pattern.compile("\\[收\\]\\s*(F\\d{3,})\\s*(.*)", Pattern.DOTALL);

    /**
     * 解析大纲的 foreshadowing_field,登记新伏笔或回收已有伏笔。
     * 幂等:已存在的伏笔不重复创建。
     */
    @Transactional
    public void syncFromOutline(NovelOutline outline) {
        if (outline == null || outline.getForeshadowingField() == null
                || outline.getForeshadowingField().isBlank()) {
            return;
        }
        String field = outline.getForeshadowingField();
        Long projectId = outline.getProjectId();
        Integer chapterNo = outline.getChapterNo();

        // 解析 [埋] 标记 → 登记新伏笔
        Matcher pm = PLANT_RE.matcher(field);
        while (pm.find()) {
            String threadId = pm.group(2);
            String setup = pm.group(1).trim();
            registerPlant(projectId, chapterNo, threadId, setup);
        }

        // 解析 [收] 标记 → 回收已有伏笔
        Matcher rm = RESOLVE_RE.matcher(field);
        while (rm.find()) {
            String threadId = rm.group(1);
            String note = rm.group(2).trim();
            markResolved(projectId, chapterNo, threadId, note);
        }
    }

    private void registerPlant(Long projectId, Integer chapterNo, String threadId, String setup) {
        if (foreshadowingRepository.findByProjectIdAndCode(projectId, threadId).isPresent()) {
            return; // 幂等:已存在
        }
        Foreshadowing f = new Foreshadowing();
        f.setProjectId(projectId);
        f.setCode(threadId);
        f.setTitle(setup.length() > 200 ? setup.substring(0, 200) : setup);
        f.setType("plot_mystery");
        f.setPlantedChapterNo(chapterNo);
        f.setCurrentStatus(ForeshadowingStatus.已埋设);
        f.setRiskLevel("major");
        f.setNotes("[埋]" + setup + "(" + threadId + ")");
        foreshadowingRepository.save(f);
        log.info("伏笔登记: project={}, threadId={}, chapter={}, setup={}",
                projectId, threadId, chapterNo, setup.substring(0, Math.min(40, setup.length())));
    }

    private void markResolved(Long projectId, Integer chapterNo, String threadId, String note) {
        foreshadowingRepository.findByProjectIdAndCode(projectId, threadId).ifPresent(f -> {
            if (f.getCurrentStatus() == ForeshadowingStatus.已回收) {
                return; // 已回收,幂等
            }
            // 防过早回收(2026-06-26):长线伏笔(如核心法宝来历)不应在埋设当章或远早于预期章被 [收]。
            // 实测 project7 模型在 ch1 同时 [埋][收] F001(墨色残印,长线)→ 台账被污染。
            // 1) 同章/更早埋设+回收一律拒绝。
            if (chapterNo != null && f.getPlantedChapterNo() != null
                    && chapterNo <= f.getPlantedChapterNo()) {
                log.warn("拒绝过早回收: threadId={} 埋设第{}章,本章第{}章(同章/过早,保留状态)",
                        threadId, f.getPlantedChapterNo(), chapterNo);
                return;
            }
            // 2) 若声明了预期回收章且本章未到,拒绝。
            if (f.getExpectedPayoffChapterNo() != null && chapterNo != null
                    && chapterNo < f.getExpectedPayoffChapterNo()) {
                log.warn("拒绝过早回收: threadId={} 预期第{}章回收,本章仅第{}章(保留状态)",
                        threadId, f.getExpectedPayoffChapterNo(), chapterNo);
                return;
            }
            f.setCurrentStatus(ForeshadowingStatus.已回收);
            f.setActualPayoffChapterNo(chapterNo);
            String existingNotes = f.getNotes() != null ? f.getNotes() + " | " : "";
            f.setNotes(existingNotes + "[收]" + threadId + " " + note);
            foreshadowingRepository.save(f);
            log.info("伏笔回收: project={}, threadId={}, chapter={}", projectId, threadId, chapterNo);
        });
    }
}
