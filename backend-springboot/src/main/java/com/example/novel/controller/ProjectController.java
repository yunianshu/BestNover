package com.example.novel.controller;

import com.example.novel.dto.ProjectDto;
import com.example.novel.service.ProjectCleanupService;
import com.example.novel.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectCleanupService projectCleanupService;

    @PostMapping
    public ResponseEntity<ProjectDto.Response> create(@Valid @RequestBody ProjectDto.CreateRequest req) {
        return ResponseEntity.ok(projectService.create(req));
    }

    @GetMapping
    public ResponseEntity<List<ProjectDto.Response>> list() {
        return ResponseEntity.ok(projectService.list());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(projectService.get(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProjectDto.Response> update(@PathVariable Long id,
                                                      @Valid @RequestBody ProjectDto.UpdateRequest req) {
        return ResponseEntity.ok(projectService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        projectService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/{id}/clear-generated-data")
    public ResponseEntity<Map<String, Object>> clearGeneratedData(@PathVariable Long id) {
        return ResponseEntity.ok(projectCleanupService.clearGeneratedData(id));
    }
}
