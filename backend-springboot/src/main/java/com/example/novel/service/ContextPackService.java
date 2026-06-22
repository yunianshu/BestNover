package com.example.novel.service;

import com.example.novel.domain.*;
import com.example.novel.dto.ContextPackCreateRequest;
import com.example.novel.dto.ContextPackItemResponse;
import com.example.novel.dto.ContextPackResponse;
import com.example.novel.enums.ContextPackStatus;
import com.example.novel.enums.ForeshadowingStatus;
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
