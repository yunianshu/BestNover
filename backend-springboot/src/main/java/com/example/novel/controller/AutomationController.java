package com.example.novel.controller;

import com.example.novel.dto.AutomationRequest;
import com.example.novel.dto.AutomationStatusResponse;
import com.example.novel.service.AutomationService;
import com.example.novel.service.JobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Slf4j
public class AutomationController {

    private final AutomationService automationService;
    private final JobService jobService;

    @PostMapping("/api/automation/start")
    public ResponseEntity<AutomationStatusResponse> start(@RequestBody AutomationRequest request) {
        String jobId = automationService.startAutomation(request);
        return ResponseEntity.ok(AutomationStatusResponse.from(jobService.getJobStatus(jobId)));
    }

    @GetMapping("/api/automation/status/{jobId}")
    public ResponseEntity<AutomationStatusResponse> status(@PathVariable String jobId) {
        return ResponseEntity.ok(AutomationStatusResponse.from(jobService.getJobStatus(jobId)));
    }

    @GetMapping("/api/automation/active")
    public ResponseEntity<List<AutomationStatusResponse>> active() {
        List<Map<String, Object>> jobs = jobService.listRunningAutomationJobs();
        return ResponseEntity.ok(jobs.stream().map(AutomationStatusResponse::from).toList());
    }

    @PostMapping("/api/automation/{jobId}/stop")
    public ResponseEntity<AutomationStatusResponse> stop(@PathVariable String jobId) {
        automationService.stopAutomation(jobId);
        return ResponseEntity.ok(AutomationStatusResponse.from(jobService.getJobStatus(jobId)));
    }
}
