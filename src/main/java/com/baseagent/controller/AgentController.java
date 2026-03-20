package com.baseagent.controller;

import com.baseagent.dto.RunRequest;
import com.baseagent.dto.RunResponse;
import com.baseagent.model.RunRecord;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.ExecutionService;
import com.baseagent.service.PlannerService;
import com.baseagent.service.SystemRegistryService;
import jakarta.validation.Valid;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/")
@Slf4j
public class AgentController {

    private final ExecutionService executionService;
    private final PlannerService plannerService;
    private final SystemRegistryService systemRegistryService;

    public AgentController(ExecutionService executionService,
                          PlannerService plannerService,
                          SystemRegistryService systemRegistryService) {
        this.executionService = executionService;
        this.plannerService = plannerService;
        this.systemRegistryService = systemRegistryService;
    }

    @PostMapping("run")
    public ResponseEntity<RunResponse> run(@Valid @RequestBody RunRequest request) {
        log.info("Received run request");

        // 【修复NPE】使用 Optional 处理系统选择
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
        RunRecord record = executionService.createRun(request.getPrompt());

        // Execute run
        record = executionService.executeRun(record.getRunId(), system.getId());

        return ResponseEntity.ok(RunResponse.fromRunRecord(record));
    }

    @GetMapping("run/{runId}")
    public ResponseEntity<RunResponse> getRun(@PathVariable String runId) {
        return executionService.getRun(runId)
                .map(record -> ResponseEntity.ok(RunResponse.fromRunRecord(record)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("run/{runId}/approve")
    public ResponseEntity<RunResponse> approve(@PathVariable String runId) {
        RunRecord record = executionService.approve(runId);
        return ResponseEntity.ok(RunResponse.fromRunRecord(record));
    }

    @PostMapping("run/{runId}/reject")
    public ResponseEntity<RunResponse> reject(@PathVariable String runId) {
        RunRecord record = executionService.reject(runId);
        return ResponseEntity.ok(RunResponse.fromRunRecord(record));
    }

    @PostMapping("run/{runId}/resume")
    public ResponseEntity<RunResponse> resume(@PathVariable String runId) {
        RunRecord record = executionService.resume(runId);
        return ResponseEntity.ok(RunResponse.fromRunRecord(record));
    }

    @GetMapping("runs")
    public ResponseEntity<List<RunResponse>> listRuns(@RequestParam(defaultValue = "20") int limit) {
        List<RunResponse> runs = executionService.listRuns(limit).stream()
                .map(RunResponse::fromRunRecord)
                .collect(Collectors.toList());
        return ResponseEntity.ok(runs);
    }

    @GetMapping("systems")
    public ResponseEntity<List<SystemManifest>> listSystems() {
        return ResponseEntity.ok(systemRegistryService.getAllSystems());
    }

    @GetMapping("health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }
}
