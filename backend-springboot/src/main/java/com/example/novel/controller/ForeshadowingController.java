package com.example.novel.controller;

import com.example.novel.dto.ForeshadowingDto;
import com.example.novel.service.ForeshadowingLedgerService;
import com.example.novel.service.ForeshadowingService;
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
public class ForeshadowingController {

    private final ForeshadowingService foreshadowingService;
    private final ForeshadowingLedgerService ledgerService;

    @PostMapping("/projects/{projectId}/foreshadowings")
    public ResponseEntity<ForeshadowingDto.Response> create(@PathVariable Long projectId,
                                                            @Valid @RequestBody ForeshadowingDto.CreateRequest req) {
        return ResponseEntity.ok(foreshadowingService.create(projectId, req));
    }

    @GetMapping("/projects/{projectId}/foreshadowings")
    public ResponseEntity<List<ForeshadowingDto.Response>> list(@PathVariable Long projectId) {
        return ResponseEntity.ok(foreshadowingService.listByProject(projectId));
    }

    @GetMapping("/projects/{projectId}/foreshadowing-ledger")
    public ResponseEntity<ForeshadowingLedgerService.Ledger> ledger(@PathVariable Long projectId,
                                                                     @RequestParam(defaultValue = "100") int totalChapters) {
        return ResponseEntity.ok(ledgerService.buildLedger(projectId, totalChapters));
    }

    @GetMapping("/foreshadowings/{id}")
    public ResponseEntity<ForeshadowingDto.Response> get(@PathVariable Long id) {
        return ResponseEntity.ok(foreshadowingService.get(id));
    }

    @PutMapping("/foreshadowings/{id}")
    public ResponseEntity<ForeshadowingDto.Response> update(@PathVariable Long id,
                                                            @Valid @RequestBody ForeshadowingDto.UpdateRequest req) {
        return ResponseEntity.ok(foreshadowingService.update(id, req));
    }

    @DeleteMapping("/foreshadowings/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        foreshadowingService.delete(id);
        Map<String, Object> result = new HashMap<>();
        result.put("deleted", true);
        return ResponseEntity.ok(result);
    }
}
