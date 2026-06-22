package com.example.novel.controller;

import com.example.novel.dto.ContextPackCreateRequest;
import com.example.novel.dto.ContextPackResponse;
import com.example.novel.service.ContextPackService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ContextPackController {

    private final ContextPackService contextPackService;

    @GetMapping("/api/projects/{projectId}/context-packs")
    public ResponseEntity<List<ContextPackResponse>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(contextPackService.listByProject(projectId));
    }

    @PostMapping("/api/projects/{projectId}/context-packs")
    public ResponseEntity<ContextPackResponse> create(@PathVariable Long projectId, @RequestBody ContextPackCreateRequest request) {
        return ResponseEntity.ok(contextPackService.create(projectId, request));
    }

    @GetMapping("/api/context-packs/{id}")
    public ResponseEntity<ContextPackResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(contextPackService.get(id));
    }

    @PostMapping("/api/context-packs/{id}/preview")
    public ResponseEntity<Map<String, String>> preview(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("content", contextPackService.preview(id)));
    }
}
