package com.example.novel.controller;

import com.example.novel.domain.ForbiddenPhrase;
import com.example.novel.service.ForbiddenPhraseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class ForbiddenPhraseController {

    private final ForbiddenPhraseService forbiddenPhraseService;

    @GetMapping("/api/projects/{projectId}/forbidden-phrases")
    public ResponseEntity<List<Map<String, Object>>> list(@PathVariable Long projectId) {
        List<ForbiddenPhrase> phrases = forbiddenPhraseService.listByProject(projectId);
        return ResponseEntity.ok(phrases.stream().map(this::toMap).collect(Collectors.toList()));
    }

    private Map<String, Object> toMap(ForbiddenPhrase p) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", p.getId());
        map.put("projectId", p.getProjectId());
        map.put("phrase", p.getPhrase());
        map.put("phraseType", p.getPhraseType());
        map.put("severity", p.getSeverity());
        map.put("maxCountPerChapter", p.getMaxCountPerChapter());
        map.put("replacementStrategy", p.getReplacementStrategy());
        map.put("enabled", p.getEnabled());
        return map;
    }
}
