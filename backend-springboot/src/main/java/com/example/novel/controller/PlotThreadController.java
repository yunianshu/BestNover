package com.example.novel.controller;

import com.example.novel.dto.PlotThreadDto;
import com.example.novel.service.PlotThreadService;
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
public class PlotThreadController {

    private final PlotThreadService plotThreadService;

    @PostMapping("/projects/{projectId}/plot-threads")
    public ResponseEntity<PlotThreadDto.Response> create(@PathVariable Long projectId,
                                                         @Valid @RequestBody PlotThreadDto.CreateRequest req) {
        return ResponseEntity.ok(plotThreadService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/plot-threads")
    public ResponseEntity<List<PlotThreadDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(plotThreadService.listByProject(projectId));
    }

    @GetMapping("/plot-threads/{id}")
    public ResponseEntity<PlotThreadDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(plotThreadService.get(id));
    }

    @PutMapping("/plot-threads/{id}")
    public ResponseEntity<PlotThreadDto.Response> update(@PathVariable Long id,
                                                         @Valid @RequestBody PlotThreadDto.UpdateRequest req) {
        return ResponseEntity.ok(plotThreadService.update(id, req));
    }

    @DeleteMapping("/plot-threads/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        plotThreadService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }
}
