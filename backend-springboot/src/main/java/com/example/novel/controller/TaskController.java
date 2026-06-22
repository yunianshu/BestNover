package com.example.novel.controller;

import com.example.novel.dto.TaskDto;
import com.example.novel.service.TaskService;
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
public class TaskController {

    private final TaskService taskService;

    @PostMapping("/projects/{projectId}/tasks")
    public ResponseEntity<TaskDto.Response> create(@PathVariable Long projectId,
                                                   @Valid @RequestBody TaskDto.CreateRequest req) {
        return ResponseEntity.ok(taskService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/tasks")
    public ResponseEntity<List<TaskDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(taskService.listByProject(projectId));
    }

    @GetMapping("/tasks/{id}")
    public ResponseEntity<TaskDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.get(id));
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<TaskDto.Response> update(@PathVariable Long id,
                                                   @Valid @RequestBody TaskDto.UpdateRequest req) {
        return ResponseEntity.ok(taskService.update(id, req));
    }

    @PostMapping("/tasks/{id}/complete")
    public ResponseEntity<TaskDto.Response> complete(@PathVariable Long id,
                                                     @Valid @RequestBody(required = false) TaskDto.CompleteRequest req) {
        return ResponseEntity.ok(taskService.complete(id, req));
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        taskService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }
}
