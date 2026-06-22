package com.example.novel.controller;

import com.example.novel.dto.BibleDto;
import com.example.novel.service.BibleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BibleController {

    private final BibleService bibleService;

    @PostMapping("/projects/{projectId}/bible")
    public ResponseEntity<BibleDto.Response> create(@PathVariable Long projectId,
                                                    @Valid @RequestBody BibleDto.CreateRequest req) {
        return ResponseEntity.ok(bibleService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/bible")
    public ResponseEntity<List<BibleDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(bibleService.listByProject(projectId));
    }

    @PutMapping("/bible/{id}")
    public ResponseEntity<BibleDto.Response> update(@PathVariable Long id,
                                                    @Valid @RequestBody BibleDto.UpdateRequest req) {
        return ResponseEntity.ok(bibleService.update(id, req));
    }
}
