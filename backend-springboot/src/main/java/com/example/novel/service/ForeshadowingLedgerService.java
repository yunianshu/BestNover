package com.example.novel.service;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.repository.ForeshadowingRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 全书伏笔台账（参考 Node/scripts/core/foreshadowing_ledger.py）。
 * 解析 foreshadowing.notes 中的 [埋]/[收] 标记，检测 dangling 线程。
 *
 * <p>dangling 判定口径(单一来源):基准章号 >= mustResolveBy 且未回收。
 * 门禁({@link #danglingThreads})与展示({@link #buildLedger(Long, int, int)})共用此口径。
 */
@Service
@RequiredArgsConstructor
public class ForeshadowingLedgerService {

    private final ForeshadowingRepository foreshadowingRepository;

    private static final Pattern PLANT_RE = Pattern.compile("\\[埋\\].*?\\(?\\s*(F\\d{3,})\\s*\\)?", Pattern.DOTALL);
    private static final Pattern RESOLVE_RE = Pattern.compile("\\[收\\]\\s*(F\\d{3,})\\s*(.*)", Pattern.DOTALL);
    private static final Pattern THREAD_ID_RE = Pattern.compile("^F(\\d{3,})$");

    private static final Map<String, Double> CATEGORY_RESOLVE_RATIO = Map.of(
        "character_internal", 0.40,
        "plot_mystery", 0.50,
        "world_rule", 0.95,
        "power_system", 0.60,
        "relationship", 0.25
    );

    @Data
    public static class Thread {
        private String id;
        private int plantedAt;
        private String setup;
        private String category;
        private String priority;
        private String status;
        private int mustResolveBy;
        private Integer resolvedAt;
        private String resolution;
    }

    @Data
    public static class Ledger {
        private int total;
        private int resolved;
        private int dangling;
        private int criticalDangling;
        private List<Thread> threads;
        /** 标记 dangling 时所用的基准章号;0 表示用全书视角(向后兼容)。 */
        private int asOfChapter;
    }

    /**
     * 全书视角台账快照(向后兼容):基准章 = totalChapters。
     * 等价于 {@link #buildLedger(Long, int, int)} 且 asOfChapter = totalChapters。
     * 保留给前端展示与历史调用方;门禁判定请用 {@link #danglingThreads}。
     */
    public Ledger buildLedger(Long projectId, int totalChapters) {
        return buildLedger(projectId, totalChapters, totalChapters);
    }

    /**
     * 以 asOfChapter 为基准构建台账:dangling 仅包含 mustResolveBy <= asOfChapter 且未回收的线程。
     * 与 {@link #danglingThreads} 共用同一口径,消除历史"快照用全书/门禁用当前章"的双口径漂移。
     *
     * @param asOfChapter 判定 dangling 的基准章号(通常=当前正生成的章号);<=0 时退化为全书视角
     */
    public Ledger buildLedger(Long projectId, int totalChapters, int asOfChapter) {
        List<Foreshadowing> foreshadowings = foreshadowingRepository.findByProjectId(projectId);
        Map<String, Thread> threads = new HashMap<>();
        int maxCode = 0;

        // 1. 先把数据库里的伏笔作为线程登记
        for (Foreshadowing f : foreshadowings) {
            if (f.getCode() == null || f.getCode().isBlank()) continue;
            Matcher m = THREAD_ID_RE.matcher(f.getCode());
            if (m.matches()) {
                maxCode = Math.max(maxCode, Integer.parseInt(m.group(1)));
            }
            Thread t = new Thread();
            t.setId(f.getCode());
            t.setPlantedAt(f.getPlantedChapterNo() != null ? f.getPlantedChapterNo() : 1);
            t.setSetup(f.getTitle());
            t.setCategory("plot_mystery");
            // 阶段2:从 DB riskLevel 映射优先级,不再硬编码 major(否则 critical_dangling 恒为 0)
            t.setPriority(mapPriority(f.getRiskLevel()));
            t.setMustResolveBy(computeMustResolveBy(t.getPlantedAt(), totalChapters, t.getCategory()));
            // 注意:currentStatus 是 ForeshadowingStatus 枚举,必须用枚举比较,
            // 此前 "已回收".equals(enum) 恒为 false,导致已回收伏笔永远不进 resolved 分支。
            ForeshadowingStatus st = f.getCurrentStatus();
            if (st == ForeshadowingStatus.已回收 || st == ForeshadowingStatus.半揭示) {
                t.setStatus("resolved");
                t.setResolvedAt(f.getActualPayoffChapterNo());
                t.setResolution(f.getNotes());
            } else {
                t.setStatus("planted");
            }
            threads.put(t.getId(), t);
        }

        // 2. 解析 notes 中的 [埋]/[收] 标记，补充或更新线程
        for (Foreshadowing f : foreshadowings) {
            Parsed parsed = parseField(f.getNotes());
            for (Plant p : parsed.getPlanted()) {
                if (p.getId() == null || p.getId().isBlank()) continue;
                Thread existing = threads.get(p.getId());
                if (existing == null) {
                    Thread t = new Thread();
                    t.setId(p.getId());
                    t.setPlantedAt(f.getPlantedChapterNo() != null ? f.getPlantedChapterNo() : 1);
                    t.setSetup(p.getSetup());
                    t.setCategory("plot_mystery");
                    // notes 解析出的新线程没有 riskLevel 锚点,走默认 major
                    t.setPriority(mapPriority(f.getRiskLevel()));
                    t.setMustResolveBy(computeMustResolveBy(t.getPlantedAt(), totalChapters, t.getCategory()));
                    t.setStatus("planted");
                    threads.put(t.getId(), t);
                    Matcher m = THREAD_ID_RE.matcher(p.getId());
                    if (m.matches()) {
                        maxCode = Math.max(maxCode, Integer.parseInt(m.group(1)));
                    }
                }
            }
            for (Resolve r : parsed.getResolved()) {
                Thread t = threads.get(r.getId());
                if (t != null && !"resolved".equals(t.getStatus())) {
                    t.setStatus("resolved");
                    t.setResolvedAt(f.getActualPayoffChapterNo() != null ? f.getActualPayoffChapterNo() : f.getExpectedPayoffChapterNo());
                    t.setResolution(r.getNote());
                }
            }
        }

        // 3. 把未回收且已过最迟回收章的标为 dangling(基准 = asOfChapter)
        //    asOfChapter<=0 时退化为全书视角,保持旧 buildLedger(projectId,totalChapters) 行为
        int baseline = asOfChapter > 0 ? asOfChapter : totalChapters;
        List<Thread> threadList = new ArrayList<>(threads.values());
        int dangling = 0;
        int criticalDangling = 0;
        int resolved = 0;
        for (Thread t : threadList) {
            if ("resolved".equals(t.getStatus())) {
                resolved++;
                continue;
            }
            if (baseline > 0 && t.getMustResolveBy() > 0 && baseline >= t.getMustResolveBy()) {
                t.setStatus("dangling");
                dangling++;
                if ("critical".equals(t.getPriority())) {
                    criticalDangling++;
                }
            }
        }

        Ledger ledger = new Ledger();
        ledger.setThreads(threadList);
        ledger.setTotal(threadList.size());
        ledger.setResolved(resolved);
        ledger.setDangling(dangling);
        ledger.setCriticalDangling(criticalDangling);
        ledger.setAsOfChapter(baseline);
        return ledger;
    }

    public List<Thread> danglingThreads(Long projectId, int asOfChapter, int totalChapters) {
        // 复用 buildLedger 的单一口径,消除历史"先 build 再过滤"的双逻辑叠加
        Ledger ledger = buildLedger(projectId, totalChapters, asOfChapter);
        List<Thread> out = new ArrayList<>();
        for (Thread t : ledger.getThreads()) {
            if ("dangling".equals(t.getStatus())) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * 把 DB 的 riskLevel 字符串映射成台账优先级。
     * critical/high → critical,major/medium → major,其余/null → major(默认)。
     * 阶段2修复:此前线程 priority 恒为 major,导致 critical_dangling 永远为 0,
     * 门禁"critical>0 阻断"形同虚设。
     */
    private static String mapPriority(String riskLevel) {
        if (riskLevel == null) return "major";
        String r = riskLevel.trim().toLowerCase();
        if (r.equals("critical") || r.equals("high") || r.equals("严重") || r.equals("高")) {
            return "critical";
        }
        if (r.equals("minor") || r.equals("low") || r.equals("轻微") || r.equals("低")) {
            return "minor";
        }
        return "major";
    }

    private int computeMustResolveBy(int plantedAt, int totalChapters, String category) {
        double ratio = CATEGORY_RESOLVE_RATIO.getOrDefault(category, CATEGORY_RESOLVE_RATIO.get("plot_mystery"));
        int offset = Math.max(1, (int) Math.round(totalChapters * ratio));
        return Math.min(plantedAt + offset, totalChapters);
    }

    private Parsed parseField(String text) {
        Parsed p = new Parsed();
        if (text == null) return p;
        Matcher pm = PLANT_RE.matcher(text);
        while (pm.find()) {
            String raw = pm.group(0);
            String tid = pm.group(1);
            String setup = raw.replaceFirst("\\[埋\\]", "").trim();
            setup = setup.replaceAll("\\(?\\s*" + Pattern.quote(tid) + "\\s*\\)?\\s*$", "").trim();
            p.getPlanted().add(new Plant(tid, setup));
        }
        Matcher rm = RESOLVE_RE.matcher(text);
        while (rm.find()) {
            p.getResolved().add(new Resolve(rm.group(1), rm.group(2).trim()));
        }
        return p;
    }

    @Data
    private static class Parsed {
        private List<Plant> planted = new ArrayList<>();
        private List<Resolve> resolved = new ArrayList<>();
    }

    @Data
    private static class Plant {
        private String id;
        private String setup;
        Plant(String id, String setup) { this.id = id; this.setup = setup; }
    }

    @Data
    private static class Resolve {
        private String id;
        private String note;
        Resolve(String id, String note) { this.id = id; this.note = note; }
    }
}
