package com.example.novel.controller;

import com.example.novel.dto.ChapterDto;
import com.example.novel.dto.ChapterVersionDto;
import com.example.novel.service.ChapterService;
import com.example.novel.service.ChapterVersionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChapterController {

    private final ChapterService chapterService;
    private final ChapterVersionService chapterVersionService;

    @PostMapping("/projects/{projectId}/chapters")
    public ResponseEntity<ChapterDto.Response> create(@PathVariable Long projectId,
                                                      @Valid @RequestBody ChapterDto.CreateRequest req) {
        return ResponseEntity.ok(chapterService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/chapters")
    public ResponseEntity<List<ChapterDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(chapterService.listByProject(projectId));
    }

    @GetMapping("/chapters/{id}")
    public ResponseEntity<ChapterDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(chapterService.get(id));
    }

    @PutMapping("/chapters/{id}")
    public ResponseEntity<ChapterDto.Response> update(@PathVariable Long id,
                                                      @Valid @RequestBody ChapterDto.UpdateRequest req) {
        return ResponseEntity.ok(chapterService.update(id, req));
    }

    @DeleteMapping("/chapters/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        chapterService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/chapters/{id}/versions")
    public ResponseEntity<ChapterVersionDto.Response> createVersion(@PathVariable Long id,
                                                                    @Valid @RequestBody ChapterVersionDto.CreateRequest req) {
        if (!id.equals(req.getChapterId())) {
            req.setChapterId(id);
        }
        return ResponseEntity.ok(chapterVersionService.create(req));
    }

    @GetMapping("/chapters/{id}/versions")
    public ResponseEntity<List<ChapterVersionDto.Response>> listVersions(@PathVariable Long id) {
        return ResponseEntity.ok(chapterVersionService.listByChapter(id));
    }
}
