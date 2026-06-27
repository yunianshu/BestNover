package com.example.novel.service;

import com.example.novel.domain.*;
import com.example.novel.dto.*;
import com.example.novel.enums.*;
import com.example.novel.exception.NotFoundException;
import com.example.novel.enums.PlotThreadStatus;
import com.example.novel.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChapterCommitService {

    private final ChapterCommitRepository chapterCommitRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final CharacterRepository characterRepository;
    private final CharacterStateRepository characterStateRepository;
    private final ForeshadowingRepository foreshadowingRepository;
    private final PlotThreadRepository plotThreadRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    private static final String DEFAULT_COMMIT = """
        {
          "chapterNo": 1,
          "title": "",
          "summary": "",
          "events": [],
          "characterStateUpdates": [],
          "foreshadowingUpdates": [],
          "plotThreadUpdates": [],
          "newTasks": [],
          "continuityRisks": []
        }
        """;



    private final AiWorkerClient aiWorkerClient;

    @Transactional
    public ChapterCommit extractCommit(Long projectId, Long chapterId, Long versionId) {
        Chapter chapter = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NotFoundException("Chapter not found: " + chapterId));
        ChapterVersion version = chapterVersionRepository.findById(versionId)
            .orElseThrow(() -> new NotFoundException("ChapterVersion not found: " + versionId));

        String commitJson;
        if (aiWorkerClient.isApiKeyAvailable()) {
            Map<String, Object> result = aiWorkerClient.syncExtractCommit(
                version.getContent() != null ? version.getContent() : "",
                chapter.getChapterNo()
            );
            try {
                commitJson = objectMapper.writeValueAsString(result);
            } catch (Exception e) {
                log.warn("Failed to serialize worker commit result, using default", e);
                commitJson = buildCommitFromContent(version.getContent(), chapter.getChapterNo());
            }
        } else {
            commitJson = buildCommitFromContent(version.getContent(), chapter.getChapterNo());
        }

        ChapterCommit commit = new ChapterCommit();
        commit.setProjectId(projectId);
        commit.setChapterId(chapterId);
        commit.setVersionId(versionId);
        commit.setCommitJson(commitJson);
        commit.setStatus(CommitStatus.pending);
        return chapterCommitRepository.save(commit);
    }

    @Transactional
    public AiApplyCommitResponse applyCommit(Long commitId) {
        ChapterCommit commit = chapterCommitRepository.findById(commitId)
            .orElseThrow(() -> new NotFoundException("ChapterCommit not found: " + commitId));

        ApplyCommitStats stats = new ApplyCommitStats();
        try {
            JsonNode root = objectMapper.readTree(commit.getCommitJson());
            Long projectId = commit.getProjectId();
            Chapter chapter = chapterRepository.findById(commit.getChapterId()).orElse(null);

            // 1. 更新章节摘要
            if (root.has("summary") && chapter != null) {
                String summary = root.get("summary").asText();
                if (summary != null && !summary.isEmpty()) {
                    chapter.setSummary(summary);
                    chapterRepository.save(chapter);
                    stats.setSummaries(stats.getSummaries() + 1);
                }
            }

            // 2. 角色状态更新
            if (root.has("characterStateUpdates")) {
                for (JsonNode node : root.get("characterStateUpdates")) {
                    String name = node.path("characterName").asText();
                    characterRepository.findByProjectId(projectId).stream()
                        .filter(c -> c.getName().equals(name)).findFirst()
                        .ifPresent(character -> {
                            CharacterState state = new CharacterState();
                            state.setProjectId(projectId);
                            state.setCharacterId(character.getId());
                            state.setChapterNo(chapter != null ? chapter.getChapterNo() : null);
                            state.setCurrentLocation(node.path("currentLocation").asText(null));
                            state.setPhysicalState(node.path("physicalState").asText(null));
                            state.setMentalState(node.path("mentalState").asText(null));
                            state.setKnownInformation(node.path("knownInformation").asText(null));
                            state.setUnknownInformation(node.path("unknownInformation").asText(null));
                            state.setRelationshipState(node.path("relationshipChanges").asText(null));
                            state.setCurrentGoal(node.path("currentGoal").asText(null));
                            // 境界跟踪+校验(2026-06-26):查前值,仅记录合法变迁(同级/单阶前进);
                            // 倒退/跳级默认拒绝(记 warn,沿用前值),保 2000 章境界单调不漂移。
                            String newRealmRaw = node.path("currentRealm").asText(null);
                            String priorRealm = characterStateRepository
                                .findFirstByProjectIdAndCharacterIdOrderByCreatedAtDesc(projectId, character.getId())
                                .map(CharacterState::getCurrentRealm).orElse(null);
                            com.example.novel.enums.CultivationRealm.Change realmChange =
                                com.example.novel.enums.CultivationRealm.classify(priorRealm, newRealmRaw);
                            if (realmChange == com.example.novel.enums.CultivationRealm.Change.LEGAL) {
                                state.setCurrentRealm(newRealmRaw);
                            } else {
                                if (realmChange == com.example.novel.enums.CultivationRealm.Change.REGRESSION
                                        || realmChange == com.example.novel.enums.CultivationRealm.Change.JUMP) {
                                    log.warn("境界非法变迁,忽略并沿用前值: 角色={} {} -> {} ({})",
                                        name, priorRealm, newRealmRaw, realmChange);
                                }
                                state.setCurrentRealm(priorRealm); // 非法或未提及:沿用前值,保持连续
                            }
                            characterStateRepository.save(state);
                            stats.setCharacterStates(stats.getCharacterStates() + 1);
                        });
                }
            }

            // 3. 伏笔更新
            if (root.has("foreshadowingUpdates")) {
                for (JsonNode node : root.get("foreshadowingUpdates")) {
                    String code = node.path("code").asText();
                    foreshadowingRepository.findByProjectIdAndCode(projectId, code).ifPresent(f -> {
                        String status = node.path("status").asText();
                        if (status != null && !status.isEmpty()) {
                            try {
                                f.setCurrentStatus(ForeshadowingStatus.valueOf(status));
                            } catch (IllegalArgumentException e) {
                                log.warn("Unknown foreshadowing status: {}", status);
                            }
                        }
                        String note = node.path("note").asText();
                        if (note != null && !note.isEmpty()) {
                            f.setNotes((f.getNotes() != null ? f.getNotes() + "\n" : "") + note);
                        }
                        foreshadowingRepository.save(f);
                        stats.setForeshadowings(stats.getForeshadowings() + 1);
                    });
                }
            }

            // 4. 剧情线更新
            if (root.has("plotThreadUpdates")) {
                for (JsonNode node : root.get("plotThreadUpdates")) {
                    String code = node.path("code").asText();
                    plotThreadRepository.findByProjectId(projectId).stream()
                        .filter(p -> code.equals(p.getCode())).findFirst()
                        .ifPresent(pt -> {
                            if (node.has("status")) {
                                try {
                                    pt.setCurrentStatus(PlotThreadStatus.valueOf(node.get("status").asText()));
                                } catch (IllegalArgumentException e) {
                                    pt.setCurrentStatus(PlotThreadStatus.ongoing);
                                }
                            }
                            if (node.has("progressNote")) {
                                String note = node.get("progressNote").asText();
                                pt.setNotes((pt.getNotes() != null ? pt.getNotes() + "\n" : "") + note);
                            }
                            plotThreadRepository.save(pt);
                        });
                }
            }

            // 5. 新增任务
            if (root.has("newTasks")) {
                for (JsonNode node : root.get("newTasks")) {
                    Task task = new Task();
                    task.setProjectId(projectId);
                    try {
                        task.setTaskType(TaskType.valueOf(node.path("taskType").asText("write_chapter")));
                    } catch (IllegalArgumentException e) {
                        task.setTaskType(TaskType.write_chapter);
                    }
                    task.setTitle(node.path("title").asText("新任务"));
                    task.setDescription(node.path("description").asText());
                    try {
                        task.setPriority(node.has("priority") ? TaskPriority.valueOf(node.get("priority").asText()) : TaskPriority.medium);
                    } catch (IllegalArgumentException e) {
                        task.setPriority(TaskPriority.medium);
                    }
                    task.setStatus(TaskStatus.pending);
                    if (node.has("dueChapterNo") && !node.get("dueChapterNo").isNull()) {
                        task.setDueChapterNo(node.get("dueChapterNo").asInt());
                    }
                    taskRepository.save(task);
                    stats.setTasks(stats.getTasks() + 1);
                }
            }

            // 6. 更新项目字数
            if (chapter != null && chapter.getWordCount() != null) {
                projectRepository.findById(projectId).ifPresent(project -> {
                    long current = project.getCurrentWords() != null ? project.getCurrentWords() : 0L;
                    project.setCurrentWords(current + chapter.getWordCount());
                    projectRepository.save(project);
                });
            }

            commit.setStatus(CommitStatus.applied);
            commit.setAppliedAt(LocalDateTime.now());
            chapterCommitRepository.save(commit);

            AiApplyCommitResponse response = new AiApplyCommitResponse();
            response.setStatus("applied");
            response.setUpdated(stats);
            return response;
        } catch (Exception e) {
            log.error("Failed to apply commit {}", commitId, e);
            throw new RuntimeException("Apply commit failed: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public ChapterCommit getCommit(Long id) {
        return chapterCommitRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("ChapterCommit not found: " + id));
    }

    @Transactional
    public ChapterCommit save(ChapterCommit commit) {
        return chapterCommitRepository.save(commit);
    }

    @Transactional
    public void saveCommitJson(Long commitId, String commitJson) {
        ChapterCommit commit = chapterCommitRepository.findById(commitId)
            .orElseThrow(() -> new NotFoundException("ChapterCommit not found: " + commitId));
        commit.setCommitJson(commitJson);
        chapterCommitRepository.save(commit);
    }

    private String buildCommitFromContent(String content, Integer chapterNo) {
        try {
            JsonNode root = objectMapper.readTree(DEFAULT_COMMIT);
            if (chapterNo != null) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) root).put("chapterNo", chapterNo);
            }
            String summary = content != null ? content.replaceAll("\\s+", "").substring(0, Math.min(80, content.replaceAll("\\s+", "").length())) + "..." : "";
            ((com.fasterxml.jackson.databind.node.ObjectNode) root).put("summary", summary);
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            log.warn("Failed to build default commit", e);
            return DEFAULT_COMMIT;
        }
    }
}
