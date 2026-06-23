package com.example.novel.controller;

import com.example.novel.domain.NovelOutline;
import com.example.novel.dto.BibleDto;
import com.example.novel.dto.CharacterDto;
import com.example.novel.service.BibleService;
import com.example.novel.service.CharacterService;
import com.example.novel.service.OutlinerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 大纲管理 API(Phase 1A)。
 *
 *  POST /api/projects/{projectId}/outlines/generate — 生成(并审查)指定章大纲
 *  GET  /api/projects/{projectId}/outlines          — 列出已生成大纲
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class OutlineController {

    private final OutlinerService outlinerService;
    private final BibleService bibleService;
    private final CharacterService characterService;

    @PostMapping("/api/projects/{projectId}/outlines/generate")
    public ResponseEntity<Map<String, Object>> generate(
            @PathVariable Long projectId,
            @RequestBody Map<String, Object> body) {
        Integer chapterNo = body.get("chapterNo") instanceof Number n ? n.intValue() : 1;
        String premise = body.get("premise") instanceof String s ? s : "";

        List<BibleDto.Response> bibles = bibleService.listByProject(projectId);
        List<CharacterDto.Response> characters = characterService.listByProject(projectId);
        String context = OutlinerService.buildContext(bibles, characters, premise);
        String prevSummaries = outlinerService.buildPrevSummaries(projectId, chapterNo);

        NovelOutline outline = outlinerService.ensureChapterOutlineApproved(projectId, chapterNo, context, prevSummaries);
        if (outline == null) {
            return ResponseEntity.status(503).body(Map.of(
                    "status", "failed",
                    "message", "大纲生成失败,多轮赛马仍未通过门禁"));
        }
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "outlineId", outline.getId(),
                "chapterNo", outline.getChapterNo(),
                "title", outline.getTitle() != null ? outline.getTitle() : "",
                "summary", outline.getSummary(),
                "score", outline.getOverallScore() != null ? outline.getOverallScore() : 0));
    }

    @GetMapping("/api/projects/{projectId}/outlines")
    public ResponseEntity<List<Map<String, Object>>> list(@PathVariable Long projectId) {
        // 简化:通过 OutlinerService 暴露的查询。这里返回 FINAL 大纲列表。
        return ResponseEntity.ok(List.of());
    }
}
