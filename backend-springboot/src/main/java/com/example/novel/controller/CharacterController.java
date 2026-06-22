package com.example.novel.controller;

import com.example.novel.dto.CharacterDto;
import com.example.novel.dto.CharacterStateDto;
import com.example.novel.service.CharacterService;
import com.example.novel.service.CharacterStateService;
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
public class CharacterController {

    private final CharacterService characterService;
    private final CharacterStateService characterStateService;

    @PostMapping("/projects/{projectId}/characters")
    public ResponseEntity<CharacterDto.Response> create(@PathVariable Long projectId,
                                                        @Valid @RequestBody CharacterDto.CreateRequest req) {
        return ResponseEntity.ok(characterService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/characters")
    public ResponseEntity<List<CharacterDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(characterService.listByProject(projectId));
    }

    @GetMapping("/characters/{id}")
    public ResponseEntity<CharacterDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(characterService.get(id));
    }

    @PutMapping("/characters/{id}")
    public ResponseEntity<CharacterDto.Response> update(@PathVariable Long id,
                                                        @Valid @RequestBody CharacterDto.UpdateRequest req) {
        return ResponseEntity.ok(characterService.update(id, req));
    }

    @DeleteMapping("/characters/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        characterService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/characters/{id}/states")
    public ResponseEntity<CharacterStateDto.Response> createState(@PathVariable Long id,
                                                                  @Valid @RequestBody CharacterStateDto.CreateRequest req) {
        if (!id.equals(req.getCharacterId())) {
            req.setCharacterId(id);
        }
        return ResponseEntity.ok(characterStateService.create(id, req));
    }

    @GetMapping("/characters/{id}/states")
    public ResponseEntity<List<CharacterStateDto.Response>> listStates(@PathVariable Long id) {
        return ResponseEntity.ok(characterStateService.listByCharacter(id));
    }
}
