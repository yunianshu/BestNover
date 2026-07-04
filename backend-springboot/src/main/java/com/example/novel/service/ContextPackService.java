package com.example.novel.service;

import com.example.novel.domain.*;
import com.example.novel.dto.ContextPackCreateRequest;
import com.example.novel.dto.ContextPackItemResponse;
import com.example.novel.dto.ContextPackResponse;
import com.example.novel.enums.ContextPackStatus;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.enums.OutlineStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.*;
import com.example.novel.domain.Character;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ContextPackService {

    private final ContextPackRepository contextPackRepository;
    private final ContextPackItemRepository contextPackItemRepository;
    private final BibleRepository bibleRepository;
    private final TaskRepository taskRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;
    private final CharacterStateRepository characterStateRepository;
    private final ForeshadowingRepository foreshadowingRepository;
    private final PlotThreadRepository plotThreadRepository;
    private final AuthorStyleProfileRepository authorStyleProfileRepository;
    private final ForbiddenPhraseRepository forbiddenPhraseRepository;
    private final ProjectRepository projectRepository;
    private final OutlineRepository outlineRepository;
    private final JobService jobService;

    @Transactional
    public ContextPackResponse create(Long projectId, ContextPackCreateRequest request) {
        projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));

        Task task = null;
        if (request.getTaskId() != null) {
            task = taskRepository.findById(request.getTaskId())
                .orElseThrow(() -> new NotFoundException("Task not found: " + request.getTaskId()));
        }

        Integer chapterNo = request.getChapterNo() != null ? request.getChapterNo()
            : (task != null ? task.getRelatedChapterNo() : null);

        ContextPack pack = new ContextPack();
        pack.setProjectId(projectId);
        pack.setTaskId(request.getTaskId());
        pack.setChapterNo(chapterNo);
        pack.setTitle("上下文包 - 项目" + projectId + " 第" + (chapterNo != null ? chapterNo : "?") + "章");
        pack.setStatus(ContextPackStatus.generating);
        pack.setTokenEstimate(0);
        pack = contextPackRepository.save(pack);

        List<ContextPackItem> items = assembleItems(pack, projectId, task, chapterNo);
        int totalTokens = items.stream().mapToInt(i -> i.getTokenEstimate() != null ? i.getTokenEstimate() : 0).sum();

        StringBuilder content = new StringBuilder();
        content.append("# 本次 AI 任务上下文包\n\n");
        content.append("## 一、任务说明\n");
        content.append("- 项目：").append(projectId).append("\n");
        content.append("- 章节：").append(chapterNo != null ? chapterNo : "未指定").append("\n");
        content.append("- 任务类型：").append(task != null && task.getTaskType() != null ? task.getTaskType().name() : "write_chapter").append("\n");
        content.append("- 本章目标：").append(task != null ? task.getDescription() : "").append("\n\n");

        String sections = items.stream().collect(Collectors.groupingBy(ContextPackItem::getItemType)).entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(e -> {
                StringBuilder sb = new StringBuilder("## ").append(sectionTitle(e.getKey())).append("\n");
                e.getValue().forEach(i -> sb.append("### ").append(i.getTitle()).append("\n").append(i.getContent()).append("\n\n"));
                return sb.toString();
            }).collect(Collectors.joining("\n"));
        content.append(sections);

        pack.setContent(content.toString());
        pack.setTokenEstimate(totalTokens);
        pack.setStatus(ContextPackStatus.ready);
        pack = contextPackRepository.save(pack);
        return toResponse(pack, items);
    }

    @Transactional(readOnly = true)
    public List<ContextPackResponse> listByProject(Long projectId) {
        List<ContextPack> packs = contextPackRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
        return packs.stream()
            .map(pack -> {
                List<ContextPackItem> items = contextPackItemRepository.findByContextPackIdOrderByPriorityDesc(pack.getId());
                return toResponse(pack, items);
            })
            .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ContextPackResponse get(Long id) {
        ContextPack pack = contextPackRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("ContextPack not found: " + id));
        List<ContextPackItem> items = contextPackItemRepository.findByContextPackIdOrderByPriorityDesc(id);
        return toResponse(pack, items);
    }

    @Transactional(readOnly = true)
    public String preview(Long id) {
        ContextPack pack = contextPackRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("ContextPack not found: " + id));
        return pack.getContent() != null ? pack.getContent() : "";
    }

    /**
     * 为某章【实时重建】上下文内容。修复连贯性缺陷(发现#11)：
     * 自动化逐章生成时复用同一份早期 context pack，其中"最近章节摘要"恒为旧值/空，
     * 导致 writer 失去跨章信号、每章漂移。本方法不落库，按当前 DB 状态重新组装，
     * 并注入：①真实章号强约束 ②前章正文摘要(取实际正文截断，非空 summary) ③角色/伏笔当前态。
     */
    @Transactional(readOnly = true)
    public String buildFreshContent(Long projectId, Integer chapterNo) {
        Project project = projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));

        StringBuilder content = new StringBuilder();
        content.append("# 本次 AI 任务上下文包\n\n");

        // 小说圣经
        List<Bible> bibles = bibleRepository.findByProjectIdOrderByPriorityDesc(projectId);
        if (!bibles.isEmpty()) {
            content.append("## 二、小说圣经(最高规则，不得违背)\n");
            for (Bible b : bibles) {
                if (Boolean.TRUE.equals(b.getIsLocked()) || (b.getPriority() != null && b.getPriority() >= 5)) {
                    content.append("### ").append(b.getTitle()).append("\n")
                        .append("[").append(b.getSectionType()).append("] ").append(b.getContent()).append("\n\n");
                }
            }
        }

        // 主角档案锁定 + 前章正文摘要(取真实正文截断)
        List<Character> characters = characterRepository.findByProjectId(projectId);
        content.append("## 三、角色档案(锁定，全程不得变更核心属性)\n");
        for (Character c : characters) {
            content.append("### ").append(c.getName())
                .append(c.getRoleType() != null ? "(" + c.getRoleType() + ")" : "").append("\n");
            if (c.getDescription() != null) content.append("- 外貌/身份：").append(c.getDescription()).append("\n");
            if (c.getPersonality() != null) content.append("- 性格：").append(c.getPersonality()).append("\n");
            if (c.getMotivation() != null) content.append("- 动机：").append(c.getMotivation()).append("\n");
            if (c.getForbiddenChanges() != null)
                content.append("- 【禁止变更】：").append(c.getForbiddenChanges()).append("\n");
            // 最新角色状态
            characterStateRepository.findFirstByProjectIdAndCharacterIdOrderByCreatedAtDesc(projectId, c.getId())
                .ifPresent(state -> content.append("- 当前状态：位置=").append(n(state.getCurrentLocation()))
                    .append(" 心理=").append(n(state.getMentalState()))
                    .append(" 已知=").append(n(state.getKnownInformation())).append("\n"));
            content.append("\n");
        }

        // 章节锁定 + 任务说明(含每章变化的章号 → 动态段)置于固定金矿(圣经/角色档案)之后，
        // 避免它在开头截断前缀、导致圣经/角色档案无法命中 MiniMax 上下文缓存。
        content.append("## 〇、章节锁定(必须遵守)\n");
        content.append("- 当前正写作的是【第 ").append(chapterNo).append(" 章】。正文标题必须写「第")
            .append(chapterNo).append("章」或具象标题，**严禁写成「第1章」「第一章」**(那会破坏全书章节顺序)。\n");
        content.append("- 本章是全书第 ").append(chapterNo).append(" 章，前 ").append(Math.max(0, chapterNo - 1))
            .append(" 章已写完，本章必须**接续**前文剧情推进，不得重开新案或重复开场。\n\n");

        content.append("## 一、任务说明\n");
        content.append("- 项目：").append(project.getName()).append(" (id=").append(projectId).append(")\n");
        content.append("- 当前章节号：").append(chapterNo).append("\n");
        content.append("- 风格：").append(project.getStyle() != null ? project.getStyle() : "").append("\n\n");

        // 前章正文摘要(关键：用真实正文截断，解决 recent_summary 为空问题)
        List<Chapter> recentChapters = chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(
            projectId, chapterNo != null ? chapterNo : Integer.MAX_VALUE);
        if (!recentChapters.isEmpty()) {
            content.append("## 四、前章正文(逐章阅读以保持连贯，本章必须紧接最后一章结尾)\n");
            int shown = 0;
            for (Chapter c : recentChapters) {
                if (shown++ >= 3) break;
                String full = c.getContent() != null ? c.getContent() : "";
                // 摘要=开头200字+结尾300字(保留开场与钩子)，若 summary 非空优先
                String summary = c.getSummary();
                String excerpt;
                if (summary != null && !summary.isBlank()) {
                    excerpt = summary;
                } else if (full.length() > 600) {
                    excerpt = full.substring(0, 200) + "\n……(中略)……\n" + full.substring(full.length() - 300);
                } else {
                    excerpt = full;
                }
                content.append("### 第").append(c.getChapterNo()).append("章正文摘要\n")
                    .append(excerpt).append("\n\n");
            }
        }

        // 所有 FINAL 大纲(本章 + 前章共用一次查询)
        List<NovelOutline> prevOutlines = outlineRepository.findByProjectIdAndStatusOrderByIdAsc(
            projectId, OutlineStatus.FINAL);

        // 本章大纲(必须执行,禁止偏离)——#正文循环修复:此前 buildFreshContent 只注入前章
        // 大纲做去重,从未注入本章 FINAL 大纲,writer 拿不到"本章该写什么",退回保守续写导致
        // "行动→遇袭→救援"等结构循环。现注入 chapterGoal/keyEvents/storyBeat/payoffDesign。
        NovelOutline currentOutline = prevOutlines.stream()
            .filter(o -> chapterNo != null && chapterNo.equals(o.getChapterNo()))
            .findFirst().orElse(null);
        if (currentOutline != null) {
            content.append("## 四甲、本章大纲(本章必须执行,禁止偏离本节列出的关键事件)\n");
            content.append("下面是本章已过审的大纲。正文**必须围绕**这些关键事件推进,"
                + "逐条落实,不得跳过、不得替换为其他事件。这是本章剧情的唯一权威蓝图。\n\n");
            if (currentOutline.getChapterGoal() != null && !currentOutline.getChapterGoal().isBlank()) {
                content.append("### 本章目标\n").append(currentOutline.getChapterGoal()).append("\n\n");
            }
            String keyEv = extractKeyEventsText(currentOutline.getKeyEvents());
            if (keyEv != null && !keyEv.isBlank()) {
                content.append("### 本章关键事件(逐条执行,顺序可调但不得遗漏/替换)\n");
                for (String ev : keyEv.split("；")) {
                    if (!ev.isBlank()) {
                        content.append("- ").append(ev).append("\n");
                    }
                }
                content.append("\n");
            }
            if (currentOutline.getStoryBeat() != null && !currentOutline.getStoryBeat().isBlank()) {
                content.append("### 本章节拍\n").append(currentOutline.getStoryBeat())
                    .append("(全书结构位置,决定本章的叙事基调与转折强度)\n\n");
            }
            if (currentOutline.getPayoffDesign() != null && !currentOutline.getPayoffDesign().isBlank()) {
                content.append("### 本章回收设计\n").append(currentOutline.getPayoffDesign()).append("\n\n");
            }
            if (currentOutline.getLocation() != null && !currentOutline.getLocation().isBlank()) {
                content.append("### 本章场景\n").append(currentOutline.getLocation()).append("\n\n");
            }
            if (currentOutline.getChapterHook() != null && !currentOutline.getChapterHook().isBlank()) {
                content.append("### 本章结尾钩子\n").append(currentOutline.getChapterHook()).append("\n\n");
            }
        }

        // 前章已用事件模式(去重约束,避免正文层事件循环)
        List<NovelOutline> recentOutlines = prevOutlines.stream()
            .filter(o -> o.getChapterNo() != null && o.getChapterNo() < chapterNo)
            .sorted(java.util.Comparator.comparing(NovelOutline::getChapterNo).reversed())
            .limit(5)
            .collect(java.util.stream.Collectors.toList());
        if (!recentOutlines.isEmpty()) {
            content.append("## 四补、前章已用事件(去重约束 · 本章禁止重复同类事件模式)\n");
            content.append("下面是最近几章已发生的关键事件。本章正文**不得重复**这些事件模式"
                + "(如:反复「遇袭→被救→揭示信息」、反复「读取尸体→能力反噬」、反复「母亲真相揭露」)。\n");
            for (NovelOutline o : recentOutlines) {
                String ev = extractKeyEventsText(o.getKeyEvents());
                if (ev != null && ev.length() > 200) ev = ev.substring(0, 200) + "...";
                content.append("- 第").append(o.getChapterNo()).append("章(")
                    .append(o.getStoryBeat() != null ? o.getStoryBeat() : "?").append("): ")
                    .append(ev).append("\n");
            }
            content.append("\n");
        }

        // 能力数值状态锁定(从 power_system 圣经提取规则 + 追踪前章使用次数)
        String powerRule = bibles.stream()
            .filter(b -> "power_system".equals(b.getSectionType()))
            .map(Bible::getContent).findFirst().orElse(null);
        if (powerRule != null && !powerRule.isBlank()) {
            content.append("## 四补二、能力系统规则(数值锁定,正文必须严格遵守,禁止漂移)\n");
            content.append(powerRule).append("\n");
            // P0 题材隔离(2026-06-26):下方"使用次数追踪 + 每日3次上限/头痛鼻血失明"
            // 是"七秒记忆"主角能力专属约束。仅当能力规则确属该项目时追加;
            // 其他题材(如仙侠)只沿用上方通用 powerRule,不注入伪造的次数/代价约束。
            // 注:该项目能力规则正文用"7秒"(阿拉伯数字)描述,故两种写法都判。
            if (powerRule.contains("7秒") || powerRule.contains("七秒")) {
                // 追踪前章能力使用次数(粗略:统计前3章正文含"触发七秒/读取/第三次使用"等关键词)
                int recentUses = 0;
                String useKeywords = "触发七秒|读取了|第三次使用|第二次使用|七秒能力";
                for (Chapter rc : recentChapters) {
                    String rcText = rc.getContent() != null ? rc.getContent() : "";
                    java.util.regex.Matcher um = java.util.regex.Pattern
                        .compile(useKeywords).matcher(rcText);
                    while (um.find()) recentUses++;
                }
                content.append("【本章能力使用约束】前几章已累计触发约 ").append(recentUses)
                    .append(" 次。能力每日上限3次,过量则头痛/鼻血/短暂失明。本章若使用能力,"
                        + "必须明确次数与代价,不得与「每日3次上限」矛盾,不得凭空突破。\n\n");
            } else {
                content.append("\n");
            }
        }

        // 当前境界(2026-06-26):列出主要角色最新境界,让正文可见,防境界漂移
        List<Character> realmChars = characterRepository.findByProjectId(projectId);
        java.util.List<String> realmLines = new java.util.ArrayList<>();
        for (Character pc : realmChars) {
            String realm = characterStateRepository
                .findFirstByProjectIdAndCharacterIdOrderByCreatedAtDesc(projectId, pc.getId())
                .map(CharacterState::getCurrentRealm).orElse(null);
            if (realm != null && !realm.isBlank()) {
                realmLines.add("- " + pc.getName() + ": " + realm);
            }
        }
        if (!realmLines.isEmpty()) {
            content.append("## 四补三、当前境界(正文必须与之一致,进阶需有代价,不得倒退)\n");
            for (String rl : realmLines) content.append(rl).append("\n");
            content.append("\n");
        }

        // 未回收伏笔(当前真实状态)
        List<Foreshadowing> foreshadowings = foreshadowingRepository.findByProjectIdAndCurrentStatusNot(
            projectId, ForeshadowingStatus.已回收);
        if (!foreshadowings.isEmpty()) {
            content.append("## 五、伏笔台账(当前状态，按编号推进，禁止重复埋设已埋伏笔)\n");
            for (Foreshadowing f : foreshadowings) {
                content.append("- ").append(f.getCode()).append(" ").append(f.getTitle())
                    .append(" | 状态=").append(f.getCurrentStatus())
                    .append(" | 埋设于第").append(f.getPlantedChapterNo()).append("章")
                    .append(" | 预计回收第").append(f.getExpectedPayoffChapterNo()).append("章");
                if (f.getNotes() != null && !f.getNotes().isBlank())
                    content.append(" | 备注：").append(f.getNotes());
                content.append("\n");
            }
            content.append("\n");
        }

        return content.toString();
    }

    /**
     * 从 NovelOutline.keyEvents(jsonb JSON 数组字符串)提取纯文本事件,用"；"连接。
     * key_events 可能是 ["事件A","事件B"] 或嵌套结构,这里只取引号内长度>=4的文本片段。
     * 提取失败或入参为空时返回 null。
     */
    private static String extractKeyEventsText(String keyEvents) {
        if (keyEvents == null || keyEvents.isBlank()) {
            return null;
        }
        java.util.List<String> items = new java.util.ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("\"([^\"]{4,})\"").matcher(keyEvents);
        while (m.find()) {
            items.add(m.group(1));
        }
        return items.isEmpty() ? null : String.join("；", items);
    }


    @Transactional
    public void updateContent(Long id, Map<String, Object> payload) {
        ContextPack pack = contextPackRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("ContextPack not found: " + id));
        if (payload.get("content") != null) {
            pack.setContent(payload.get("content").toString());
        }
        if (payload.get("tokenEstimate") != null) {
            pack.setTokenEstimate(Integer.valueOf(payload.get("tokenEstimate").toString()));
        }
        if (payload.get("status") != null) {
            try {
                pack.setStatus(ContextPackStatus.valueOf(payload.get("status").toString()));
            } catch (IllegalArgumentException e) {
                // ignore
            }
        }
        contextPackRepository.save(pack);
    }

    @Transactional
    public void saveItems(Long packId, List<ContextPackItem> items) {
        ContextPack pack = contextPackRepository.findById(packId)
            .orElseThrow(() -> new NotFoundException("ContextPack not found: " + packId));
        for (ContextPackItem item : items) {
            item.setContextPackId(packId);
            item.setId(null);
        }
        contextPackItemRepository.saveAll(items);
        pack.setTokenEstimate(items.stream().mapToInt(i -> i.getTokenEstimate() != null ? i.getTokenEstimate() : 0).sum());
        contextPackRepository.save(pack);
    }

    private List<ContextPackItem> assembleItems(ContextPack pack, Long projectId, Task task, Integer chapterNo) {
        List<ContextPackItem> items = new ArrayList<>();

        // 1. 小说圣经：locked 或 priority 高
        List<Bible> bibles = bibleRepository.findByProjectIdOrderByPriorityDesc(projectId);
        for (Bible b : bibles) {
            if (Boolean.TRUE.equals(b.getIsLocked()) || (b.getPriority() != null && b.getPriority() >= 5)) {
                items.add(item(pack.getId(), "bible", "Bible", b.getId(), b.getTitle(),
                    b.getSectionType() + "\n" + b.getContent(), b.getPriority() != null ? b.getPriority() : 5,
                    estimateTokens(b.getContent())));
            }
        }

        // 2. 当前任务
        if (task != null) {
            items.add(item(pack.getId(), "task", "Task", task.getId(), task.getTitle(),
                task.getDescription(), 10, estimateTokens(task.getDescription())));
        }

        // 3. 最近 3 章摘要
        List<Chapter> recentChapters = chapterRepository.findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(projectId,
            chapterNo != null ? chapterNo : Integer.MAX_VALUE);
        int count = 0;
        for (Chapter c : recentChapters) {
            if (count++ >= 3) break;
            String summary = c.getSummary() != null ? c.getSummary() : "（暂无摘要）";
            items.add(item(pack.getId(), "recent_summary", "Chapter", c.getId(), "第" + c.getChapterNo() + "章摘要",
                summary, 8, estimateTokens(summary)));
        }

        // 4. 相关角色状态（每个角色最新一条）
        List<Character> characters = characterRepository.findByProjectId(projectId);
        for (Character c : characters) {
            characterStateRepository.findFirstByProjectIdAndCharacterIdOrderByCreatedAtDesc(projectId, c.getId())
                .ifPresent(state -> {
                    String content = String.format("角色：%s\n位置：%s\n身体：%s\n心理：%s\n已知：%s\n目标：%s",
                        c.getName(), n(state.getCurrentLocation()), n(state.getPhysicalState()),
                        n(state.getMentalState()), n(state.getKnownInformation()), n(state.getCurrentGoal()));
                    items.add(item(pack.getId(), "character_state", "CharacterState", state.getId(), c.getName() + " 状态",
                        content, 7, estimateTokens(content)));
                });
        }

        // 5. 未回收伏笔
        List<Foreshadowing> foreshadowings = foreshadowingRepository.findByProjectIdAndCurrentStatusNot(projectId, ForeshadowingStatus.已回收);
        for (Foreshadowing f : foreshadowings) {
            String content = String.format("编号：%s\n标题：%s\n状态：%s\n预计回收：%s\n备注：%s",
                f.getCode(), f.getTitle(), f.getCurrentStatus(), f.getExpectedPayoffChapterNo(), n(f.getNotes()));
            items.add(item(pack.getId(), "foreshadowing", "Foreshadowing", f.getId(), f.getCode() + " " + f.getTitle(),
                content, 7, estimateTokens(content)));
        }

        // 6. 剧情线
        List<PlotThread> threads = plotThreadRepository.findByProjectId(projectId);
        for (PlotThread t : threads) {
            items.add(item(pack.getId(), "plot_thread", "PlotThread", t.getId(), t.getTitle(),
                n(t.getDescription()) + "\n状态：" + String.valueOf(t.getCurrentStatus()), 6, estimateTokens(t.getDescription())));
        }

        // 7. 文风画像
        authorStyleProfileRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId).ifPresent(profile -> {
            String content = String.format("文风：%s\n句式：%s\n对话：%s\n叙述：%s\n情感：%s\n动作：%s",
                n(profile.getDescription()), n(profile.getSentenceRhythm()), n(profile.getDialogueStyle()),
                n(profile.getNarrationStyle()), n(profile.getEmotionStyle()), n(profile.getActionStyle()));
            items.add(item(pack.getId(), "style_rule", "AuthorStyleProfile", profile.getId(), "作者文风画像",
                content, 5, estimateTokens(content)));
        });

        // 8. 禁用词
        List<ForbiddenPhrase> phrases = forbiddenPhraseRepository.findByProjectIdAndEnabledTrue(projectId);
        if (!phrases.isEmpty()) {
            String content = phrases.stream().map(ForbiddenPhrase::getPhrase).collect(Collectors.joining("\n"));
            items.add(item(pack.getId(), "forbidden_rule", "ForbiddenPhrase", 0L, "禁用词 / 慎用词",
                content, 9, estimateTokens(content)));
        }

        // 9. 输出格式要求
        items.add(item(pack.getId(), "output_schema", "system", 0L, "输出格式要求",
            outputSchema(), 10, estimateTokens(outputSchema())));

        return contextPackItemRepository.saveAll(items);
    }

    private ContextPackItem item(Long packId, String itemType, String sourceType, Long sourceId, String title, String content, int priority, int tokens) {
        ContextPackItem item = new ContextPackItem();
        item.setContextPackId(packId);
        item.setItemType(itemType);
        item.setSourceType(sourceType);
        item.setSourceId(sourceId);
        item.setTitle(title);
        item.setContent(content);
        item.setPriority(priority);
        item.setTokenEstimate(tokens);
        return item;
    }

    private String sectionTitle(String itemType) {
        return switch (itemType) {
            case "bible" -> "二、小说最高规则";
            case "task" -> "三、本章任务";
            case "recent_summary" -> "四、最近章节摘要";
            case "character_state" -> "五、相关角色状态";
            case "foreshadowing" -> "六、相关伏笔";
            case "plot_thread" -> "七、相关剧情线";
            case "style_rule" -> "八、作者文风画像";
            case "forbidden_rule" -> "九、禁止事项";
            case "output_schema" -> "十、输出要求";
            default -> "其他";
        };
    }

    private String outputSchema() {
        return """
            请严格依据上下文包写作，不得随意新增重大设定，不得改变角色当前认知，不得提前回收伏笔。
            输出内容需包含：
            1. 本章章节计划
            2. 本章正文
            3. Chapter Commit JSON，字段包括：chapterNo, title, summary, events, characterStateUpdates, foreshadowingUpdates, plotThreadUpdates, newTasks, continuityRisks
            """;
    }

    private String n(String s) {
        return s != null ? s : "";
    }

    private int estimateTokens(String text) {
        if (text == null) return 0;
        return (int) Math.ceil(text.length() / 1.5);
    }

    private ContextPackResponse toResponse(ContextPack pack, List<ContextPackItem> items) {
        ContextPackResponse response = new ContextPackResponse();
        response.setContextPackId(pack.getId());
        response.setProjectId(pack.getProjectId());
        response.setTaskId(pack.getTaskId());
        response.setChapterNo(pack.getChapterNo());
        response.setTitle(pack.getTitle());
        response.setContent(pack.getContent());
        response.setTokenEstimate(pack.getTokenEstimate());
        response.setStatus(pack.getStatus() != null ? pack.getStatus().name() : null);
        response.setCreatedAt(pack.getCreatedAt());
        response.setItems(items.stream().map(this::toItemResponse).collect(Collectors.toList()));
        return response;
    }

    private ContextPackItemResponse toItemResponse(ContextPackItem item) {
        ContextPackItemResponse r = new ContextPackItemResponse();
        r.setId(item.getId());
        r.setItemType(item.getItemType());
        r.setSourceType(item.getSourceType());
        r.setSourceId(item.getSourceId());
        r.setTitle(item.getTitle());
        r.setContent(item.getContent());
        r.setPriority(item.getPriority());
        r.setTokenEstimate(item.getTokenEstimate());
        return r;
    }
}
