package com.example.novel.service;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.repository.ForeshadowingRepository;
import com.example.novel.service.ForeshadowingLedgerService.Ledger;
import com.example.novel.service.ForeshadowingLedgerService.Thread;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 阶段1(dangling 口径统一)+ 阶段2(riskLevel→priority 映射)回归测试。
 */
class ForeshadowingLedgerServiceTest {

    private Foreshadowing foreshadowing(String code, Integer plantedAt, ForeshadowingStatus status,
                                        String riskLevel, String notes) {
        Foreshadowing f = new Foreshadowing();
        f.setId(1L);
        f.setCode(code);
        f.setTitle(code + " 标题");
        f.setPlantedChapterNo(plantedAt);
        f.setCurrentStatus(status);
        f.setRiskLevel(riskLevel);
        f.setNotes(notes);
        return f;
    }

    private ForeshadowingLedgerService serviceWith(Foreshadowing... foreshadowings) {
        ForeshadowingRepository repo = mock(ForeshadowingRepository.class);
        when(repo.findByProjectId(1L)).thenReturn(List.of(foreshadowings));
        return new ForeshadowingLedgerService(repo);
    }

    @Test
    void danglingThreads_usesAsOfChapter_notTotalChapters() {
        // 全书 100 章;F001 在第 1 章埋设,plot_mystery → mustResolveBy = 1 + round(100*0.5) = 51
        // 当前生成到第 10 章:10 < 51,不应判 dangling
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "major", "[埋]主线谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        List<Thread> dangling = service.danglingThreads(1L, 10, 100);

        assertThat(dangling).isEmpty();
    }

    @Test
    void danglingThreads_flagsOverdue_afterMustResolveBy() {
        // F001 mustResolveBy=51;生成到第 55 章 → 应判 dangling
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "major", "[埋]主线谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        List<Thread> dangling = service.danglingThreads(1L, 55, 100);

        assertThat(dangling).hasSize(1);
        assertThat(dangling.get(0).getId()).isEqualTo("F001");
        assertThat(dangling.get(0).getStatus()).isEqualTo("dangling");
    }

    @Test
    void buildLedger_withAsOfChapter_matchesDanglingThreads() {
        // 阶段1核心断言:buildLedger(asOfChapter) 与 danglingThreads 用同一口径
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "major", "[埋]主线谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Ledger ledgerAt10 = service.buildLedger(1L, 100, 10);
        Ledger ledgerAt55 = service.buildLedger(1L, 100, 55);

        assertThat(ledgerAt10.getDangling()).isZero();
        assertThat(ledgerAt10.getAsOfChapter()).isEqualTo(10);
        assertThat(ledgerAt55.getDangling()).isEqualTo(1);
        assertThat(ledgerAt55.getAsOfChapter()).isEqualTo(55);
    }

    @Test
    void buildLedger_legacyTotalChaptersOnly_usesTotalAsBaseline() {
        // 向后兼容:旧 buildLedger(projectId, totalChapters) 用全书视角(基准=total)
        // F001 mustResolveBy=51,全书 100 → 51<=100 → dangling
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "major", "[埋]主线谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Ledger legacy = service.buildLedger(1L, 100);

        assertThat(legacy.getDangling()).isEqualTo(1);
        assertThat(legacy.getAsOfChapter()).isEqualTo(100);
    }

    @Test
    void resolvedForeshadowing_neverCountedAsDangling() {
        // 已回收的伏笔,即使过 mustResolveBy 也不算 dangling
        Foreshadowing resolved = foreshadowing("F001", 1, ForeshadowingStatus.已回收, "major", "[埋]主线谜团(F001)");
        resolved.setActualPayoffChapterNo(30);
        ForeshadowingLedgerService service = serviceWith(resolved);

        List<Thread> dangling = service.danglingThreads(1L, 90, 100);

        assertThat(dangling).isEmpty();
    }

    // ───────── 阶段2:riskLevel → priority 映射 ─────────

    @Test
    void criticalRiskLevel_countsAsCriticalDangling() {
        // 阶段2核心:riskLevel=critical 的过期伏笔应计入 criticalDangling(此前恒为 0)
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "critical", "[埋]核心谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Ledger ledger = service.buildLedger(1L, 100, 55);

        assertThat(ledger.getCriticalDangling()).isEqualTo(1);
        assertThat(ledger.getDangling()).isEqualTo(1);
        Thread t = ledger.getThreads().get(0);
        assertThat(t.getPriority()).isEqualTo("critical");
    }

    @Test
    void highRiskLevel_mapsToCritical() {
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "high", "[埋]核心谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Thread t = service.buildLedger(1L, 100, 55).getThreads().get(0);

        assertThat(t.getPriority()).isEqualTo("critical");
    }

    @Test
    void nullRiskLevel_defaultsToMajor() {
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, null, "[埋]普通谜团(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Thread t = service.buildLedger(1L, 100, 55).getThreads().get(0);

        assertThat(t.getPriority()).isEqualTo("major");
    }

    @Test
    void lowRiskLevel_mapsToMinor() {
        Foreshadowing f = foreshadowing("F001", 1, ForeshadowingStatus.已埋设, "low", "[埋]支线(F001)");
        ForeshadowingLedgerService service = serviceWith(f);

        Thread t = service.buildLedger(1L, 100, 55).getThreads().get(0);

        assertThat(t.getPriority()).isEqualTo("minor");
    }
}
