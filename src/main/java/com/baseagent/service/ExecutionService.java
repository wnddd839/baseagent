package com.baseagent.service;

import com.baseagent.config.AgentProperties;
import com.baseagent.executor.HttpExecutor;
import com.baseagent.executor.SystemExecutor;
import com.baseagent.executor.SystemExecutorRegistry;
import com.baseagent.exception.*;
import com.baseagent.mcp.McpClient;
import com.baseagent.model.*;
import com.baseagent.repository.ApprovalRepository;
import com.baseagent.repository.PlanRepository;
import com.baseagent.repository.RunRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class ExecutionService {

    private final RunRepository runRepository;
    private final ApprovalRepository approvalRepository;
    private final PlanRepository planRepository;
    private final SystemRegistryService systemRegistry;
    private final PolicyService policyService;
    private final HttpExecutor httpExecutor;
    private final SystemExecutorRegistry executorRegistry;
    private final ObjectMapper objectMapper;
    private final CheckpointService checkpointService;
    private final EventService eventService;
    private final AgentProperties agentProperties;
    private final McpClient mcpClient;

    @Transactional
    public RunRecord createRun(String userInput) {
        String runId = "run_" + UUID.randomUUID().toString().substring(0, 8);

        RunRecord record = RunRecord.builder()
                .runId(runId)
                .userInput(userInput)
                .status(RunRecord.STATUS_CREATED)
                .outcome(RunRecord.OUTCOME_SELECTED)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return runRepository.save(record);
    }

    @Transactional
    public RunRecord executeRun(String runId, String selectedSystemId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        // Get system manifest
        SystemManifest system = systemRegistry.getSystem(selectedSystemId)
                .orElseThrow(() -> new SystemNotFoundException(selectedSystemId));

        // Update record
        record.setSelectedSystem(selectedSystemId);
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setCurrentStep("step_1");
        record.setUpdatedAt(LocalDateTime.now());

        // Check policy - does this require approval?
        boolean needsApproval = policyService.requiresApproval(system);
        if (needsApproval) {
            // Create approval request and persist
            String approvalId = "apv_" + UUID.randomUUID().toString().substring(0, 8);
            ApprovalRequest approvalRequest = ApprovalRequest.builder()
                    .approvalId(approvalId)
                    .runId(runId)
                    .stepId(record.getCurrentStep())
                    .status(ApprovalRequest.STATUS_PENDING)
                    .build();
            approvalRepository.save(approvalRequest);

            record.setStatus(RunRecord.STATUS_AWAITING_APPROVAL);
            record.setPendingApprovalId(approvalId);
            record.setCurrentStep("awaiting_approval");
            return runRepository.save(record);
        }

        // Execute directly
        return executePlan(record, system);
    }

    private RunRecord executePlan(RunRecord record, SystemManifest system) {
        Map<String, Object> executionContext = new HashMap<>();
        try {
            log.info("Starting execution: runId={}, system={}", record.getRunId(), system.getId());

            // 【新增】记录步骤开始事件
            eventService.recordStepStarted(record.getRunId(), record.getCurrentStep(), 
                system.getId(), "execute");

            // Check for existing checkpoint to resume from
            executionContext.put("run_id", record.getRunId());
            executionContext.put("system_id", system.getId());
            executionContext.put("user_input", record.getUserInput());

            // Try to restore from checkpoint if resuming
            Optional<Checkpoint> lastCheckpoint = checkpointService.getLastCheckpoint(record.getRunId());
            if (lastCheckpoint.isPresent()) {
                log.info("Resuming from checkpoint: runId={}, stepId={}",
                    record.getRunId(), lastCheckpoint.get().getStepId());
                Map<String, Object> restored = checkpointService.restoreContext(lastCheckpoint.get());
                if (restored != null) {
                    executionContext = restored;
                }
            }

            Map<String, Object> result;
            String executionMode = resolveExecutionMode();

            switch (executionMode) {
                case "mcp":
                    result = executeViaMcp(system, record, executionContext);
                    break;
                case "hybrid":
                    try {
                        result = executeViaMcp(system, record, executionContext);
                    } catch (ExecutionException ex) {
                        log.warn("MCP execution failed in hybrid mode, fallback to HTTP: runId={}, systemId={}, error={}",
                                record.getRunId(), system.getId(), ex.getMessage());
                        result = executeViaHttp(system, record, executionContext);
                    }
                    break;
                case "http":
                default:
                    result = executeViaHttp(system, record, executionContext);
                    break;
            }

            // Save checkpoint after successful execution
            PlanStep step = PlanStep.builder()
                    .stepId(record.getCurrentStep())
                    .status(PlanStep.STATUS_SUCCEEDED)
                    .outputRef(objectMapper.writeValueAsString(result))
                    .build();
            checkpointService.saveCheckpoint(record.getRunId(), step, executionContext);

            // 【新增】记录步骤完成事件
            eventService.recordStepCompleted(record.getRunId(), record.getCurrentStep(), result);

            // Update record with result
            record.setStatus(RunRecord.STATUS_SUCCEEDED);
            record.setCurrentStep("completed");
            record.setArtifactRefs(objectMapper.writeValueAsString(List.of(result)));

            log.info("Execution completed: runId={}, status={}", record.getRunId(), record.getStatus());

        } catch (Exception e) {
            log.error("Execution failed: {}", e.getMessage(), e);
            
            // 【新增】记录步骤失败事件
            eventService.recordStepFailed(record.getRunId(), record.getCurrentStep(), e.getMessage());
            
            // 保存失败 checkpoint
            PlanStep failedStep = PlanStep.builder()
                    .stepId(record.getCurrentStep())
                    .status(PlanStep.STATUS_FAILED)
                    .outputRef(e.getMessage())
                    .build();
            checkpointService.saveCheckpoint(record.getRunId(), failedStep, executionContext);

            record.setStatus(RunRecord.STATUS_FAILED);
            record.setCurrentStep("failed");
        }

        record.setUpdatedAt(LocalDateTime.now());
        return runRepository.save(record);
    }

    private String resolveExecutionMode() {
        if (agentProperties == null || agentProperties.getExecution() == null) {
            return "http";
        }
        String mode = agentProperties.getExecution().getMode();
        if (mode == null || mode.isBlank()) {
            return "http";
        }

        String normalizedMode = mode.toLowerCase(Locale.ROOT);
        if (!"http".equals(normalizedMode) && !"mcp".equals(normalizedMode) && !"hybrid".equals(normalizedMode)) {
            log.warn("Unknown execution mode: {}, fallback to http", mode);
            return "http";
        }
        return normalizedMode;
    }

    private Map<String, Object> executeViaHttp(SystemManifest system, RunRecord record,
                                               Map<String, Object> executionContext) {
        // 【修复NPE】检查 executorRegistry 是否为 null
        SystemExecutor executor = executorRegistry != null ?
                executorRegistry.getBestExecutor(system.getId()) : null;

        if (executor != null) {
            log.info("Using SystemExecutor: {} for system: {}",
                    executor.getClass().getSimpleName(), system.getId());

            SystemExecutionContext execContext = SystemExecutionContext.builder()
                    .executionId(record.getRunId())
                    .systemId(system.getId())
                    .input(Map.of("user_input", record.getUserInput()))
                    .config(executionContext)
                    .build();

            SystemExecutionResult execResult = executor.execute(execContext);

            if (!execResult.isSuccess()) {
                throw new ExecutionException(
                        "System execution failed: " + execResult.getErrorMessage(),
                        "System execution failed");
            }

            return execResult.getData();
        }

        log.info("No SystemExecutor found for system: {}, falling back to HTTP executor", system.getId());

        Map<String, Object> request = new HashMap<>();
        request.put("system_id", system.getId());
        request.put("action", "execute");
        request.put("params", Map.of("user_input", record.getUserInput()));
        request.put("context", executionContext);

        Map<String, Object> result = httpExecutor.execute(system.getEndpoint(), request);
        if (result == null) {
            throw new ExecutionException("HTTP execution failed: empty response");
        }
        if ("error".equals(String.valueOf(result.get("status")))) {
            String errorMessage = String.valueOf(result.get("error"));
            throw new ExecutionException("HTTP execution failed: " + errorMessage, "External system execution failed");
        }
        return result;
    }

    private Map<String, Object> executeViaMcp(SystemManifest system, RunRecord record,
                                              Map<String, Object> executionContext) {
        // 【修复NPE】检查 mcpClient 是否为 null
        if (mcpClient == null) {
            throw new ExecutionException("MCP client is not available");
        }

        Map<String, Object> arguments = new HashMap<>();
        arguments.put("system_id", system.getId());
        arguments.put("user_input", record.getUserInput());
        arguments.put("context", executionContext);

        Map<String, Object> result = mcpClient.toolsCall(system.getEndpoint(), "execute", arguments);

        if (result == null) {
            throw new ExecutionException("MCP execution failed: empty response");
        }
        if ("error".equals(String.valueOf(result.get("status"))) || result.containsKey("error")) {
            String errorMessage = String.valueOf(result.getOrDefault("error", "unknown error"));
            throw new ExecutionException("MCP execution failed: " + errorMessage, "External MCP execution failed");
        }

        return result;
    }

    @Transactional
    public RunRecord approve(String runId) {
        // Find run by runId
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        // Get pending approval id from record
        String approvalId = record.getPendingApprovalId();
        if (approvalId == null) {
            throw new ApprovalException("No pending approval for run: " + runId, "No pending approval for this run");
        }

        // Find approval request by approvalId
        ApprovalRequest approvalRequest = approvalRepository.findByApprovalId(approvalId)
                .orElseThrow(() -> new ApprovalException("Approval request not found: " + approvalId));

        // 【修复TD-001】校验审批请求与运行记录的关联一致性
        if (!approvalRequest.getRunId().equals(runId)) {
            log.error("Approval request runId mismatch: expected={}, actual={}",
                    runId, approvalRequest.getRunId());
            throw new ApprovalException("Approval request does not belong to this run");
        }

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus())) {
            throw new InvalidStateException("Run is not awaiting approval: " + record.getStatus());
        }
        if (!ApprovalRequest.STATUS_PENDING.equals(approvalRequest.getStatus())) {
            throw new ApprovalException("Approval request is not pending: " + approvalRequest.getStatus());
        }

        // Update approval request status
        approvalRequest.setStatus(ApprovalRequest.STATUS_APPROVED);
        approvalRequest.setResolvedAt(LocalDateTime.now());
        approvalRepository.save(approvalRequest);

        // 添加审计日志
        log.info("Approving run: runId={}, approvalId={}", runId, approvalId);

        // Resume execution
        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new InvalidStateException("Run has no selected system: " + runId, "No system selected for this run");
        }
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new SystemNotFoundException(systemId));

        // 【修复TD-002】恢复currentStep到原始步骤ID
        String originalStepId = approvalRequest.getStepId();
        if (originalStepId != null && !originalStepId.isBlank() && !"awaiting_approval".equals(originalStepId)) {
            record.setCurrentStep(originalStepId);
            log.info("Restored currentStep to: {}", originalStepId);
        } else {
            // 如果没有记录原始步骤，回退到step_1
            record.setCurrentStep("step_1");
            log.warn("Approval request missing stepId, defaulting to step_1: approvalId={}", approvalId);
        }

        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());

        return executePlan(record, system);
    }

    @Transactional
    public RunRecord resume(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!canResume(record)) {
            throw new InvalidStateException("Run cannot be resumed: " + record.getStatus());
        }
        if (RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus())) {
            throw new InvalidStateException("Run awaiting approval must be approved before resume: " + runId);
        }

        Integer currentResumeCount = record.getResumeCount();
        record.setResumeCount(currentResumeCount == null ? 1 : currentResumeCount + 1);
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setUpdatedAt(LocalDateTime.now());

        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new InvalidStateException("Run has no selected system: " + runId, "No system selected");
        }
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new SystemNotFoundException(systemId));

        return executePlan(record, system);
    }

    public boolean canResume(RunRecord record) {
        String status = record.getStatus();
        return RunRecord.STATUS_FAILED.equals(status);
    }

    public Optional<RunRecord> getRun(String runId) {
        return runRepository.findByRunId(runId);
    }

    public List<RunRecord> listRuns(int limit) {
        int safeLimit = limit > 0 ? limit : 20;
        int boundedLimit = Math.min(safeLimit, 100);
        return runRepository.findAllByOrderByCreatedAtDesc(
                org.springframework.data.domain.PageRequest.of(0, boundedLimit)
        );
    }

    @Transactional
    public RunRecord reject(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus())) {
            throw new InvalidStateException("Run is not awaiting approval: " + record.getStatus());
        }

        // 更新关联的 ApprovalRequest 状态
        if (record.getPendingApprovalId() != null) {
            approvalRepository.findByApprovalId(record.getPendingApprovalId())
                .ifPresent(ar -> {
                    ar.setStatus(ApprovalRequest.STATUS_REJECTED);
                    ar.setResolvedAt(LocalDateTime.now());
                    approvalRepository.save(ar);
                });
        }

        // 添加审计日志
        log.info("Rejecting run: runId={}, approvalId={}", runId, record.getPendingApprovalId());

        // 更新 RunRecord
        record.setStatus(RunRecord.STATUS_FAILED);
        record.setOutcome(RunRecord.OUTCOME_DENIED);
        record.setCurrentStep("rejected");
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());

        return runRepository.save(record);
    }
}
