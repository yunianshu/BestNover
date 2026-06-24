package com.example.novel.service;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.repository.ForeshadowingRepository;
import com.example.novel.service.ForeshadowingAuditService.AuditResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 阶段3回归:伏笔门禁阈值判定(critical>0 或 major>3 阻断)。
 * 配合 AutomationService 的 enforceForeshadowGate(HARD/WARN)使用。
 */
class ForeshadowingAuditServiceTest {

    private Foreshadowing foreshadowing(String code, String riskLevel) {
        Foreshadowing f = new Foreshadowing();
        f.setId(1L);
        f.setCode(code);
        f.setTitle(code + " 标题");
        f.setPlantedChapterNo(1);
        f.setCurrentStatus(ForeshadowingStatus.已埋设);
        f.setRiskLevel(riskLevel);
        f.setNotes("[埋]" + code + " 谜团(" + code + ")");
        return f;
    }

    private ForeshadowingAuditService auditServiceWith(Foreshadowing... foreshadowings) {
        ForeshadowingRepository repo = mock(ForeshadowingRepository.class);
        when(repo.findByProjectId(1L)).thenReturn(List.of(foreshadowings));
        ForeshadowingLedgerService ledgerService = new ForeshadowingLedgerService(repo);
        return new ForeshadowingAuditService(ledgerService);
    }

    @Test
    void noDangling_passesGate() {
        // F001 mustResolveBy=51,当前第 10 章:未到期 → pass
        ForeshadowingAuditService service = auditServiceWith(foreshadowing("F001", "major"));

        AuditResult result = service.audit(1L, 10, 100);

        assertThat(result.passed).isTrue();
        assertThat(result.reason).isNull();
    }

    @Test
    void oneCriticalDangling_blocksGate() {
        // 阶段3核心:critical 伏笔过期 → audit 判阻断(critical>0)
        // F001 riskLevel=critical, planted@1, mustResolveBy=51, 当前第 55 章 → critical dangling
        ForeshadowingAuditService service = auditServiceWith(foreshadowing("F001", "critical"));

        AuditResult result = service.audit(1L, 55, 100);

        assertThat(result.passed).isFalse();
        assertThat(result.reason).contains("critical");
        assertThat(result.dangling).hasSize(1);
    }

    @Test
    void fourMajorDangling_blocksGate() {
        // major 阈值:>3 阻断。4 条 major 过期 → 阻断
        ForeshadowingAuditService service = auditServiceWith(
                foreshadowing("F001", "major"),
                foreshadowing("F002", "major"),
                foreshadowing("F003", "major"),
                foreshadowing("F004", "major"));

        AuditResult result = service.audit(1L, 55, 100);

        assertThat(result.passed).isFalse();
        assertThat(result.reason).contains("major");
        assertThat(result.dangling).hasSize(4);
    }

    @Test
    void threeMajorDangling_passesGate() {
        // major 阈值边界:恰好 3 条 → 通过(不阻断,仅警告)
        ForeshadowingAuditService service = auditServiceWith(
                foreshadowing("F001", "major"),
                foreshadowing("F002", "major"),
                foreshadowing("F003", "major"));

        AuditResult result = service.audit(1L, 55, 100);

        assertThat(result.passed).isTrue();
        assertThat(result.dangling).hasSize(3);
    }

    @Test
    void minorDangling_doesNotBlock() {
        // minor 伏笔过期 → 仅警告,不阻断
        ForeshadowingAuditService service = auditServiceWith(foreshadowing("F001", "low"));

        AuditResult result = service.audit(1L, 55, 100);

        assertThat(result.passed).isTrue();
        assertThat(result.dangling).hasSize(1);
    }
}
