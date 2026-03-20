package com.baseagent.controller;

import com.baseagent.dto.RunRequest;
import com.baseagent.dto.RunResponse;
import com.baseagent.model.*;
import com.baseagent.service.RefactoredAgentService;
import com.baseagent.service.SystemRegistryService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v2")
@Slf4j
public class EnhancedAgentController {

    @Autowired
    private RefactoredAgentService agentService;

    @Autowired
    private SystemRegistryService systemRegistryService;

    // ==================== Run Management ====================

    @PostMapping("/run")
    public ResponseEntity<RunResponse> run(@Valid @RequestBody RunRequest request) {
        log.info("Received enhanced run request");

        // 【修复Optional】使用 Optional 处理系统选择
        Optional<SystemManifest> systemOpt = systemRegistryService.selectSystem(request.getPrompt());
        if (systemOpt.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .status("error")
                            .outcome("no_match")
                            .message("No matching system found for prompt: " + request.getPrompt())
                            .build());
        }
        SystemManifest system = systemOpt.get();

        // Create run
        RunRecord record = agentService.createRun(request.getPrompt());

        // Execute run
        record = agentService.executeRun(record.getRunId(), system.getId());

        return ResponseEntity.ok(RunResponse.fromRunRecord(record));
    }

    @GetMapping("/run/{runId}")
    public ResponseEntity<RunResponse> getRun(@PathVariable String runId) {
        return agentService.getRun(runId)
                .map(record -> ResponseEntity.ok(RunResponse.fromRunRecord(record)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/run/{runId}/statistics")
    public ResponseEntity<Map<String, Object>> getRunStatistics(@PathVariable String runId) {
        Map<String, Object> stats = agentService.getRunStatistics(runId);
        if (stats.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(stats);
    }

    // ==================== Approval Management ====================

    @PostMapping("/run/{runId}/approve")
    public ResponseEntity<RunResponse> approve(@PathVariable String runId) {
        try {
            RunRecord record = agentService.approve(runId);
            return ResponseEntity.ok(RunResponse.fromRunRecord(record));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .runId(runId)
                            .status("error")
                            .message(e.getMessage())
                            .build());
        }
    }

    @PostMapping("/run/{runId}/reject")
    public ResponseEntity<RunResponse> reject(@PathVariable String runId) {
        try {
            RunRecord record = agentService.reject(runId);
            return ResponseEntity.ok(RunResponse.fromRunRecord(record));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .runId(runId)
                            .status("error")
                            .message(e.getMessage())
                            .build());
        }
    }

    // ==================== Control Methods ====================

    @PostMapping("/run/{runId}/resume")
    public ResponseEntity<RunResponse> resume(@PathVariable String runId) {
        try {
            RunRecord record = agentService.resume(runId);
            return ResponseEntity.ok(RunResponse.fromRunRecord(record));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .runId(runId)
                            .status("error")
                            .message(e.getMessage())
                            .build());
        }
    }

    @PostMapping("/run/{runId}/cancel")
    public ResponseEntity<RunResponse> cancel(@PathVariable String runId) {
        try {
            RunRecord record = agentService.cancel(runId);
            return ResponseEntity.ok(RunResponse.fromRunRecord(record));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .runId(runId)
                            .status("error")
                            .message(e.getMessage())
                            .build());
        }
    }

    @PostMapping("/run/{runId}/pause")
    public ResponseEntity<RunResponse> pause(@PathVariable String runId) {
        try {
            RunRecord record = agentService.pause(runId);
            return ResponseEntity.ok(RunResponse.fromRunRecord(record));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest()
                    .body(RunResponse.builder()
                            .runId(runId)
                            .status("error")
                            .message(e.getMessage())
                            .build());
        }
    }

    // ==================== Query Methods ====================

    @GetMapping("/runs")
    public ResponseEntity<List<RunResponse>> listRuns(@RequestParam(defaultValue = "20") int limit) {
        List<RunResponse> runs = agentService.listRuns(limit).stream()
                .map(RunResponse::fromRunRecord)
                .collect(Collectors.toList());
        return ResponseEntity.ok(runs);
    }

    @GetMapping("/plan/{planId}")
    public ResponseEntity<ExecutionPlan> getPlan(@PathVariable String planId) {
        return agentService.getPlan(planId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/run/{runId}/events")
    public ResponseEntity<List<ExecutionEvent>> getEvents(@PathVariable String runId) {
        List<ExecutionEvent> events = agentService.getEvents(runId);
        return ResponseEntity.ok(events);
    }

    @GetMapping("/run/{runId}/events/recent")
    public ResponseEntity<List<ExecutionEvent>> getRecentEvents(
            @PathVariable String runId,
            @RequestParam(defaultValue = "10") int limit) {
        List<ExecutionEvent> events = agentService.getRecentEvents(runId, limit);
        return ResponseEntity.ok(events);
    }

    // ==================== System Management ====================

    @GetMapping("/systems")
    public ResponseEntity<List<SystemManifest>> listSystems() {
        return ResponseEntity.ok(systemRegistryService.getAllSystems());
    }

    @GetMapping("/systems/{systemId}")
    public ResponseEntity<SystemManifest> getSystem(@PathVariable String systemId) {
        return systemRegistryService.getSystem(systemId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ==================== Health & Status ====================

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "version", "2.0",
            "features", "multi-step-execution,event-streaming,output-review,checkpoint-recovery"
        ));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        Map<String, Object> status = Map.of(
            "service", "Base Agent Java",
            "version", "2.0",
            "timestamp", java.time.LocalDateTime.now().toString(),
            "features", List.of(
                "Multi-step execution",
                "Event streaming",
                "Output review",
                "Checkpoint recovery",
                "Enhanced planning"
            )
        );
        return ResponseEntity.ok(status);
    }
}