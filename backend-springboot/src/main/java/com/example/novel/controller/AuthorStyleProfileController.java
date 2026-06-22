package com.example.novel.controller;

import com.example.novel.domain.AuthorStyleProfile;
import com.example.novel.service.AuthorStyleProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class AuthorStyleProfileController {

    private final AuthorStyleProfileService authorStyleProfileService;

    @GetMapping("/api/projects/{projectId}/style-profile")
    public ResponseEntity<Map<String, Object>> get(@PathVariable Long projectId) {
        return authorStyleProfileService.getByProject(projectId)
            .map(this::toMap)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.ok(new HashMap<>()));
    }

    @PostMapping("/api/projects/{projectId}/style-profile")
    public ResponseEntity<Map<String, Object>> save(@PathVariable Long projectId, @RequestBody AuthorStyleProfile profile) {
        return ResponseEntity.ok(toMap(authorStyleProfileService.saveOrUpdate(projectId, profile)));
    }

    private Map<String, Object> toMap(AuthorStyleProfile p) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", p.getId());
        map.put("projectId", p.getProjectId());
        map.put("styleName", p.getStyleName());
        map.put("description", p.getDescription());
        map.put("sentenceRhythm", p.getSentenceRhythm());
        map.put("dialogueStyle", p.getDialogueStyle());
        map.put("narrationStyle", p.getNarrationStyle());
        map.put("emotionStyle", p.getEmotionStyle());
        map.put("actionStyle", p.getActionStyle());
        map.put("preferredPatterns", p.getPreferredPatterns());
        map.put("forbiddenPatterns", p.getForbiddenPatterns());
        map.put("goodSamples", p.getGoodSamples());
        map.put("badSamples", p.getBadSamples());
        return map;
    }
}
