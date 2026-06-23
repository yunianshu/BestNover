package com.example.novel.service;

import com.example.novel.service.ForeshadowingLedgerService.Ledger;
import com.example.novel.service.ForeshadowingLedgerService.Thread;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 伏笔闭环门禁服务(Phase 1B)。
 *
 * 封装 ForeshadowingLedgerService.danglingThreads 为门禁判定,
 * 供 AutomationService 在写正文前检查(spec §5.4 模式 B 滚动窗口)。
 *
 * 门禁规则:
 *  - critical_dangling > 0 → 阻断 Writer
 *  - major_dangling > 3 → 阻断
 *  - minor → 仅警告
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ForeshadowingAuditService {

    private final ForeshadowingLedgerService ledgerService;

    public static class AuditResult {
        public final boolean passed;
        public final String reason;
        public final List<Thread> dangling;

        AuditResult(boolean passed, String reason, List<Thread> dangling) {
            this.passed = passed;
            this.reason = reason;
            this.dangling = dangling;
        }
    }

    /**
     * 检查指定章节前的伏笔闭环状态(滚动窗口模式 B)。
     * @param projectId 项目
     * @param chapterNo 当前章节(检查此章之前应回收的伏笔)
     * @param totalChapters 全书总章数(用于推算 must_resolve_by)
     */
    public AuditResult audit(Long projectId, int chapterNo, int totalChapters) {
        List<Thread> dangling = ledgerService.danglingThreads(projectId, chapterNo, totalChapters);
        long critical = dangling.stream().filter(t -> "critical".equals(t.getPriority())).count();
        long major = dangling.stream().filter(t -> "major".equals(t.getPriority())).count();

        if (critical > 0) {
            String reason = String.format("伏笔门禁阻断: %d 条 critical 伏笔未回收(章节 %d 前)", critical, chapterNo);
            log.warn(reason);
            return new AuditResult(false, reason, dangling);
        }
        if (major > 3) {
            String reason = String.format("伏笔门禁阻断: %d 条 major 伏笔未回收(超过阈值 3)", major);
            log.warn(reason);
            return new AuditResult(false, reason, dangling);
        }
        if (!dangling.isEmpty()) {
            log.info("伏笔门禁通过(含警告): {} 条 dangling(critical={}, major={})",
                    dangling.size(), critical, major);
        }
        return new AuditResult(true, null, dangling);
    }

    /** 查询台账统计(供前端展示)。 */
    public Ledger getLedger(Long projectId, int totalChapters) {
        return ledgerService.buildLedger(projectId, totalChapters);
    }
}
