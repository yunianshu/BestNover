package com.example.novel.service;

import com.example.novel.domain.Bible;
import com.example.novel.repository.BibleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 境界天梯服务(2026-06-28 改造:项目可配置)。
 *
 * 从项目 bible 的 power_system 段解析"→"分隔的境界天梯(如 凝气→筑基→…→踏天,
 * 或 魂界境-初阶→…→永恒境),用于境界单调硬校验。取代原先写死的仙逆 CultivationRealm 枚举,
 * 让任意题材(长生武道等)都能按各自天梯做境界跟踪。
 *
 * 校验粒度=大境(去掉 "-初阶/中阶" 子阶、去括号后去重),更稳健:模型写"魂界境初期"也能匹配"魂界境"。
 * 缓存按 projectId(bible 锁定后不变)。
 */
@Service
@RequiredArgsConstructor
public class RealmLadderService {

    private final BibleRepository bibleRepository;
    private final Map<Long, List<String>> fullCache = new ConcurrentHashMap<>();
    private final Map<Long, List<String>> majorCache = new ConcurrentHashMap<>();

    public enum Change { LEGAL, REGRESSION, JUMP, NA }

    /** 完整天梯(含子阶),按顺序。 */
    public List<String> getLadder(Long projectId) {
        return fullCache.computeIfAbsent(projectId, this::loadLadder);
    }

    /** 大境天梯(去子阶/去括号去重),按顺序,用于单调校验。 */
    public List<String> getMajorLadder(Long projectId) {
        return majorCache.computeIfAbsent(projectId, pid -> dedupeMajor(getLadder(pid)));
    }

    private List<String> loadLadder(Long projectId) {
        List<Bible> bibles = bibleRepository.findByProjectIdOrderByPriorityDesc(projectId);
        String power = (bibles == null) ? null : bibles.stream()
            .filter(b -> "power_system".equals(b.getSectionType()))
            .map(Bible::getContent).findFirst().orElse(null);
        if (power == null) return Collections.emptyList();
        // 定位 "天梯" 后的冒号,天梯从冒号后开始(跳过 "境界天梯(...):" 标签)
        int ti = power.indexOf("天梯");
        if (ti < 0) return Collections.emptyList();
        int colon = -1;
        for (int i = ti; i < power.length(); i++) {
            char ch = power.charAt(i);
            if (ch == '：' || ch == ':') { colon = i; break; }
        }
        if (colon < 0 || colon >= power.length() - 1) return Collections.emptyList();
        String ladderText = power.substring(colon + 1);
        if (!ladderText.contains("→")) return Collections.emptyList();
        // 按 → 切,取每段开头的境界名;遇到非境界段就停(天梯到此为止,
        // 如后续 "from→to 与代价" 是说明文字,不是天梯)
        List<String> ladder = new ArrayList<>();
        for (String part : ladderText.split("→")) {
            String tok = leadingRealm(part);
            if (tok == null) break;
            if (!ladder.contains(tok)) ladder.add(tok);
        }
        return ladder.size() >= 2 ? ladder : Collections.emptyList();
    }

    /** 取 part 开头的境界名(连续中文/连字符/·);非法或空返回 null(用于判定天梯是否结束)。 */
    private String leadingRealm(String part) {
        String t = part.trim();
        int end = t.length();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            boolean realmChar = (ch >= 0x4e00 && ch <= 0x9fff) || ch == '-' || ch == '—' || ch == '·';
            if (!realmChar) { end = i; break; }
        }
        String tok = t.substring(0, end).trim();
        if (tok.length() < 2 || tok.length() > 12) return null;
        if (tok.contains("天梯") || tok.contains("单向") || tok.contains("递进")
            || tok.contains("只能") || tok.contains("突破") || tok.contains("进阶")) return null;
        return tok;
    }

    private List<String> dedupeMajor(List<String> full) {
        List<String> major = new ArrayList<>();
        for (String r : full) {
            String m = r.split("[-—·（(]")[0].trim();
            if (!m.isEmpty() && !major.contains(m)) major.add(m);
        }
        return major;
    }

    /** text 中提到的最高大境 rank;未提到返回 null。 */
    public Integer rank(List<String> majorLadder, String text) {
        if (majorLadder == null || majorLadder.isEmpty() || text == null || text.isBlank()) return null;
        int best = -1;
        for (int i = 0; i < majorLadder.size(); i++) {
            if (text.contains(majorLadder.get(i)) && i > best) best = i;
        }
        return best >= 0 ? best : null;
    }

    /** 按项目天梯分类境界变迁(同阶/单大境前进=LEGAL;倒退=REGRESSION;跳>1大境=JUMP;无天梯或未提及=NA)。 */
    public Change classify(Long projectId, String fromText, String toText) {
        List<String> major = getMajorLadder(projectId);
        if (major.isEmpty()) return Change.NA; // 项目无天梯 → 不校验(靠 bible 软约束)
        Integer b = rank(major, toText);
        if (b == null) return Change.NA;
        Integer a = rank(major, fromText);
        if (a == null) return Change.LEGAL; // 首次记录该角色境界
        int d = b - a;
        if (d < 0) return Change.REGRESSION;
        if (d > 1) return Change.JUMP;
        return Change.LEGAL;
    }
}
