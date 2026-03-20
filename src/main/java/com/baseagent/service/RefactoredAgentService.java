package com.baseagent.service;

import com.baseagent.model.*;
import com.baseagent.executor.*;
import com.baseagent.repository.*;
import com.baseagent.exception.RunNotFoundException;
import com.baseagent.exception.ApprovalException;
import com.baseagent.exception.SystemNotFoundException;
import com.baseagent.exception.ExecutionException;
import com.baseagent.exception.InvalidStateException;
import com.baseagent.exception.PlanNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 重构后的Agent服务，整合所有增强功能
 * 提供完整的多步骤执行、事件流、输出审阅和恢复机制
 */
@Service
@Slf4j
public class RefactoredAgentService {

    @Autowired
    private RunRepository runRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private ApprovalRepository approvalRepository;

    @Autowired
    private CheckpointRepository checkpointRepository;

    @Autowired
    private ExecutionEventRepository eventRepository;

    @Autowired
    private SystemRegistryService systemRegistry;

    @Autowired
    private EnhancedPlannerService plannerService;

    @Autowired
    private EnhancedPolicyService policyService;

    @Autowired
    private EventService eventService;

    @Autowired
    private CheckpointService checkpointService;

    @Autowired
    private com.baseagent.executor.HttpExecutor httpExecutor;

    @Autowired
    private SystemExecutorRegistry executorRegistry;

    @Autowired
    private ObjectMapper objectMapper;

    // ==================== Run Management ====================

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

        RunRecord savedRecord = runRepository.save(record);
        eventService.recordRunCreated(runId, userInput);
        
        log.info("Created run: {}", runId);
        return savedRecord;
    }

    @Transactional
    public RunRecord executeRun(String runId, String selectedSystemId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        SystemManifest system = systemRegistry.getSystem(selectedSystemId)
                .orElseThrow(() -> new SystemNotFoundException(selectedSystemId));

        // Update record
        record.setSelectedSystem(selectedSystemId);
        record.setStatus(RunRecord.STATUS_PLANNING);
        record.setUpdatedAt(LocalDateTime.now());
        runRepository.save(record);

        eventService.recordRunStarted(runId, selectedSystemId);

        try {
            // Generate execution plan
            ExecutionPlan plan = plannerService.plan(record.getUserInput(), selectedSystemId);
            plan.setRunId(runId);
            plan = planRepository.save(plan);
            
            record.setPlanId(plan.getPlanId());
            record.setStatus(RunRecord.STATUS_PLANNED);
            record.setTotalSteps(plannerService.parseSteps(plan.getPlanJson()).size());
            runRepository.save(record);

            eventService.recordPlanCreated(runId, plan.getPlanId(), record.getTotalSteps());

            // Check if plan requires approval
            List<PlanStep> steps = plannerService.parseSteps(plan.getPlanJson());
            boolean needsApproval = checkPlanRequiresApproval(steps, system);
            
            if (needsApproval) {
                return createApprovalForPlan(record, plan, system);
            }

            // Execute plan
            return executePlan(record, plan, system);

        } catch (Exception e) {
            log.error("Failed to execute run {}: {}", runId, e.getMessage(), e);
            record.setStatus(RunRecord.STATUS_FAILED);
            record.setCurrentStep("failed");
            record.setUpdatedAt(LocalDateTime.now());
            
            eventService.recordRunFailed(runId, e.getMessage());
            
            return runRepository.save(record);
        }
    }

    private boolean checkPlanRequiresApproval(List<PlanStep> steps, SystemManifest system) {
        if (policyService.requiresApproval(system)) {
            return true;
        }
        
        return steps.stream().anyMatch(PlanStep::isRequiresReview);
    }

    private RunRecord createApprovalForPlan(RunRecord record, ExecutionPlan plan, SystemManifest system) {
        String approvalId = "apv_" + UUID.randomUUID().toString().substring(0, 8);
        
        ApprovalRequest approvalRequest = ApprovalRequest.builder()
                .approvalId(approvalId)
                .runId(record.getRunId())
                .stepId("plan_approval")
                .status(ApprovalRequest.STATUS_PENDING)
                .reason("Plan requires approval before execution")
                .build();
        
        approvalRepository.save(approvalRequest);

        record.setStatus(RunRecord.STATUS_AWAITING_APPROVAL);
        record.setPendingApprovalId(approvalId);
        record.setCurrentStep("awaiting_approval");
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordStepAwaitingApproval(record.getRunId(), "plan_approval", approvalId, "Plan requires approval");
        
        return runRepository.save(record);
    }

    // ==================== Plan Execution ====================

    @Transactional
    public RunRecord executePlan(RunRecord record, ExecutionPlan plan, SystemManifest system) {
        try {
            log.info("Starting plan execution: runId={}, planId={}", record.getRunId(), plan.getPlanId());

            record.setStatus(RunRecord.STATUS_RUNNING);
            record.setStartedAt(LocalDateTime.now());
            record.setCurrentStepIndex(0);
            record.setUpdatedAt(LocalDateTime.now());
            runRepository.save(record);

            plan.setStatus(ExecutionPlan.STATUS_RUNNING);
            plan.setStartedAt(LocalDateTime.now());
            planRepository.save(plan);

            List<PlanStep> steps = plannerService.parseSteps(plan.getPlanJson());
            Map<String, Object> executionContext = new HashMap<>();
            executionContext.put("run_id", record.getRunId());
            executionContext.put("plan_id", plan.getPlanId());
            executionContext.put("system_id", system.getId());

            // Execute steps in order
            for (int i = 0; i < steps.size(); i++) {
                PlanStep step = steps.get(i);
                step.setStepIndex(i);
                
                // Check dependencies
                if (!checkStepDependencies(step, steps, executionContext)) {
                    log.warn("Step {} dependencies not met, skipping", step.getStepId());
                    step.setStatus(PlanStep.STATUS_SKIPPED);
                    continue;
                }

                // Update current step
                record.setCurrentStep(step.getStepId());
                record.setCurrentStepIndex(i);
                record.setUpdatedAt(LocalDateTime.now());
                runRepository.save(record);

                // Execute step
                boolean stepSuccess = executeStep(record, step, system, executionContext);
                
                if (!stepSuccess) {
                    // Step failed
                    record.setStatus(RunRecord.STATUS_FAILED);
                    record.setCurrentStep("failed_at_" + step.getStepId());
                    record.setUpdatedAt(LocalDateTime.now());
                    
                    plan.setStatus(ExecutionPlan.STATUS_FAILED);
                    plan.setFailedSteps(plan.getFailedSteps() + 1);
                    planRepository.save(plan);
                    
                    eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                    
                    return runRepository.save(record);
                }

                // Update plan progress
                plan.setCompletedSteps(plan.getCompletedSteps() + 1);
                planRepository.save(plan);

                // Check if step requires review after execution
                if (step.isRequiresReview() && step.getReviewStatus() == null) {
                    return createApprovalForStep(record, step, system);
                }
            }

            // All steps completed successfully
            record.setStatus(RunRecord.STATUS_SUCCEEDED);
            record.setOutcome(RunRecord.OUTCOME_COMPLETED);
            record.setCurrentStep("completed");
            record.setCompletedAt(LocalDateTime.now());
            record.setUpdatedAt(LocalDateTime.now());
            
            plan.setStatus(ExecutionPlan.STATUS_COMPLETED);
            plan.setCompletedAt(LocalDateTime.now());
            planRepository.save(plan);
            
            eventService.recordRunCompleted(record.getRunId(), RunRecord.OUTCOME_COMPLETED);
            
            log.info("Plan execution completed: runId={}", record.getRunId());
            return runRepository.save(record);

        } catch (Exception e) {
            log.error("Plan execution failed: runId={}, error={}", record.getRunId(), e.getMessage(), e);
            
            record.setStatus(RunRecord.STATUS_FAILED);
            record.setCurrentStep("failed");
            record.setUpdatedAt(LocalDateTime.now());
            
            plan.setStatus(ExecutionPlan.STATUS_FAILED);
            planRepository.save(plan);
            
            eventService.recordRunFailed(record.getRunId(), e.getMessage());
            
            return runRepository.save(record);
        }
    }

    private boolean checkStepDependencies(PlanStep step, List<PlanStep> allSteps, Map<String, Object> executionContext) {
        if (step.getDependsOn() == null || step.getDependsOn().isEmpty()) {
            return true;
        }

        for (String dependencyId : step.getDependsOn()) {
            Optional<PlanStep> dependency = allSteps.stream()
                    .filter(s -> s.getStepId().equals(dependencyId))
                    .findFirst();
            
            if (dependency.isEmpty()) {
                log.warn("Dependency {} not found for step {}", dependencyId, step.getStepId());
                return false;
            }
            
            if (!PlanStep.STATUS_SUCCEEDED.equals(dependency.get().getStatus())) {
                log.warn("Dependency {} not completed for step {}", dependencyId, step.getStepId());
                return false;
            }
        }
        
        return true;
    }

    private boolean executeStep(RunRecord record, PlanStep step, SystemManifest system, Map<String, Object> executionContext) {
        try {
            log.info("Executing step: runId={}, stepId={}", record.getRunId(), step.getStepId());

            step.setStatus(PlanStep.STATUS_RUNNING);
            step.setStartedAt(LocalDateTime.now());

            eventService.recordStepStarted(record.getRunId(), step.getStepId(), step.getSystemId(), step.getAction());

            // Prepare step input
            Map<String, Object> stepInput = prepareStepInput(step, executionContext);

            // Get executor from registry
            SystemExecutor executor = executorRegistry.getBestExecutor(system.getId());

            Map<String, Object> result;
            if (executor != null) {
                // Use the new executor interface
                SystemExecutionContext execContext = SystemExecutionContext.builder()
                        .executionId(UUID.randomUUID().toString())
                        .systemId(system.getId())
                        .input(stepInput)
                        .config(executionContext)
                        .timeoutSeconds(system.getTimeoutSeconds() != null ? system.getTimeoutSeconds() : 30)
                        .maxRetries(3)
                        .build();

                SystemExecutionResult execResult = executor.execute(execContext);

                // Process execution result
                if (!execResult.isSuccess()) {
                    throw new ExecutionException("Execution failed: " + execResult.getErrorMessage());
                }

                // Convert to Map format for compatibility
                Map<String, Object> resultMap = execResult.getData() != null ?
                        execResult.getData() :
                        Map.of("output", execResult.getData());
                result = resultMap;
            } else {
                // Fallback to old HttpExecutor (backward compatibility)
                log.warn("No executor found for system: {}, falling back to HttpExecutor", system.getId());
                result = httpExecutor.execute(system.getEndpoint(), stepInput);

                if (result == null) {
                    throw new ExecutionException("HTTP execution failed: empty response");
                }

                // Fix null pointer risk: add stricter null checks and key existence validation
                if (result.containsKey("status")) {
                    Object statusObj = result.get("status");
                    if (statusObj != null && "error".equals(statusObj.toString())) {
                        String errorMessage = result.containsKey("error") ?
                                String.valueOf(result.get("error")) : "Unknown error";
                        throw new ExecutionException("HTTP execution failed: " + errorMessage);
                    }
                }
            }

            // Update step with result
            step.setStatus(PlanStep.STATUS_SUCCEEDED);
            step.setOutput(result);
            step.setCompletedAt(LocalDateTime.now());
            step.setOutputRef(objectMapper.writeValueAsString(result));

            // Update execution context with step result
            executionContext.put("step_" + step.getStepId() + "_result", result);

            // Save checkpoint
            checkpointService.saveCheckpoint(record.getRunId(), step, executionContext);

            eventService.recordStepCompleted(record.getRunId(), step.getStepId(), result);

            log.info("Step completed: runId={}, stepId={}", record.getRunId(), step.getStepId());
            return true;

        } catch (Exception e) {
            log.error("Step execution failed: runId={}, stepId={}, error={}",
                record.getRunId(), step.getStepId(), e.getMessage(), e);

            step.setStatus(PlanStep.STATUS_FAILED);
            step.setError(e.getMessage());
            step.setCompletedAt(LocalDateTime.now());

            eventService.recordStepFailed(record.getRunId(), step.getStepId(), e.getMessage());

            // Save failed checkpoint
            checkpointService.saveCheckpoint(record.getRunId(), step, executionContext);

            return false;
        }
    }

    private Map<String, Object> prepareStepInput(PlanStep step, Map<String, Object> executionContext) {
        Map<String, Object> input = new HashMap<>();
        
        if (step.getInput() != null) {
            input.putAll(step.getInput());
        }
        
        input.put("context", executionContext);
        input.put("step_id", step.getStepId());
        input.put("action", step.getAction());
        
        return input;
    }

    private RunRecord createApprovalForStep(RunRecord record, PlanStep step, SystemManifest system) {
        String approvalId = "apv_" + UUID.randomUUID().toString().substring(0, 8);
        
        String reviewReason = policyService.getReviewReason(step, system);
        
        ApprovalRequest approvalRequest = ApprovalRequest.builder()
                .approvalId(approvalId)
                .runId(record.getRunId())
                .stepId(step.getStepId())
                .status(ApprovalRequest.STATUS_PENDING)
                .reason(reviewReason)
                .build();
        
        approvalRepository.save(approvalRequest);

        record.setStatus(RunRecord.STATUS_AWAITING_REVIEW);
        record.setPendingApprovalId(approvalId);
        record.setCurrentStep("awaiting_review_" + step.getStepId());
        record.setUpdatedAt(LocalDateTime.now());
        
        step.setStatus(PlanStep.STATUS_AWAITING_REVIEW);
        step.setApprovalId(approvalId);
        step.setReviewReason(reviewReason);
        
        eventService.recordStepAwaitingApproval(record.getRunId(), step.getStepId(), approvalId, reviewReason);
        
        return runRepository.save(record);
    }

    // ==================== Approval Management ====================

    @Transactional
    public RunRecord approve(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        String approvalId = record.getPendingApprovalId();
        if (approvalId == null) {
            throw new ApprovalException("No pending approval for run: " + runId, "No pending approval for this run");
        }

        ApprovalRequest approvalRequest = approvalRepository.findByApprovalId(approvalId)
                .orElseThrow(() -> new ApprovalException("Approval request not found: " + approvalId));

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus()) && 
            !RunRecord.STATUS_AWAITING_REVIEW.equals(record.getStatus())) {
            throw new InvalidStateException("Run is not awaiting approval or review: " + record.getStatus());
        }
        
        if (!ApprovalRequest.STATUS_PENDING.equals(approvalRequest.getStatus())) {
            throw new InvalidStateException("Approval request is not pending: " + approvalRequest.getStatus());
        }

        // Update approval request
        approvalRequest.setStatus(ApprovalRequest.STATUS_APPROVED);
        approvalRequest.setResolvedAt(LocalDateTime.now());
        approvalRepository.save(approvalRequest);

        log.info("Approved run: runId={}, approvalId={}", runId, approvalId);
        eventService.recordRunApproved(runId, approvalRequest.getStepId(), approvalId);

        // Resume execution
        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new InvalidStateException("Run has no selected system: " + runId);
        }
        
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new SystemNotFoundException(systemId));

        if (record.getPlanId() == null) {
            throw new InvalidStateException("Run has no plan: " + runId);
        }
        
        ExecutionPlan plan = planRepository.findByPlanId(record.getPlanId())
                .orElseThrow(() -> new PlanNotFoundException(": " + record.getPlanId()));

        // If this was a step review approval, mark the step as approved and continue
        if (RunRecord.STATUS_AWAITING_REVIEW.equals(record.getStatus())) {
            return continueAfterStepApproval(record, plan, system, approvalRequest.getStepId());
        }

        // Otherwise, this was a plan approval, execute the plan
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());
        
        return executePlan(record, plan, system);
    }

    private RunRecord continueAfterStepApproval(RunRecord record, ExecutionPlan plan, SystemManifest system, String stepId) {
        List<PlanStep> steps = plannerService.parseSteps(plan.getPlanJson());
        
        // Find the step that was approved
        Optional<PlanStep> approvedStep = steps.stream()
                .filter(s -> s.getStepId().equals(stepId))
                .findFirst();
        
        if (approvedStep.isPresent()) {
            approvedStep.get().setReviewStatus(PlanStep.REVIEW_STATUS_APPROVED);
            approvedStep.get().setStatus(PlanStep.STATUS_SUCCEEDED);
        }

        // Continue execution from the next step
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());
        
        // Restore execution context
        Map<String, Object> executionContext = new HashMap<>();
        Optional<Checkpoint> lastCheckpoint = checkpointService.getLastCheckpoint(record.getRunId());
        if (lastCheckpoint.isPresent()) {
            Map<String, Object> restored = checkpointService.restoreContext(lastCheckpoint.get());
            if (restored != null) {
                executionContext = restored;
            }
        }
        
        // Continue executing remaining steps
        int currentStepIndex = record.getCurrentStepIndex();
        for (int i = currentStepIndex + 1; i < steps.size(); i++) {
            PlanStep step = steps.get(i);
            step.setStepIndex(i);
            
            if (!checkStepDependencies(step, steps, executionContext)) {
                log.warn("Step {} dependencies not met, skipping", step.getStepId());
                step.setStatus(PlanStep.STATUS_SKIPPED);
                continue;
            }

            record.setCurrentStep(step.getStepId());
            record.setCurrentStepIndex(i);
            record.setUpdatedAt(LocalDateTime.now());
            runRepository.save(record);

            boolean stepSuccess = executeStep(record, step, system, executionContext);
            
            if (!stepSuccess) {
                record.setStatus(RunRecord.STATUS_FAILED);
                record.setCurrentStep("failed_at_" + step.getStepId());
                record.setUpdatedAt(LocalDateTime.now());
                
                eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                
                return runRepository.save(record);
            }

            if (step.isRequiresReview() && step.getReviewStatus() == null) {
                return createApprovalForStep(record, step, system);
            }
        }

        // All steps completed
        record.setStatus(RunRecord.STATUS_SUCCEEDED);
        record.setOutcome(RunRecord.OUTCOME_COMPLETED);
        record.setCurrentStep("completed");
        record.setCompletedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordRunCompleted(record.getRunId(), RunRecord.OUTCOME_COMPLETED);
        
        return runRepository.save(record);
    }

    @Transactional
    public RunRecord reject(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus()) && 
            !RunRecord.STATUS_AWAITING_REVIEW.equals(record.getStatus())) {
            throw new InvalidStateException("Run is not awaiting approval or review: " + record.getStatus());
        }

        if (record.getPendingApprovalId() != null) {
            approvalRepository.findByApprovalId(record.getPendingApprovalId())
                .ifPresent(ar -> {
                    ar.setStatus(ApprovalRequest.STATUS_REJECTED);
                    ar.setResolvedAt(LocalDateTime.now());
                    approvalRepository.save(ar);
                });
        }

        log.info("Rejected run: runId={}, approvalId={}", runId, record.getPendingApprovalId());
        eventService.recordRunRejected(runId, null, record.getPendingApprovalId());

        record.setStatus(RunRecord.STATUS_FAILED);
        record.setOutcome(RunRecord.OUTCOME_DENIED);
        record.setCurrentStep("rejected");
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());

        return runRepository.save(record);
    }

    // ==================== Resume Management ====================

    @Transactional
    public RunRecord resume(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!canResume(record)) {
            throw new InvalidStateException("Run cannot be resumed: " + record.getStatus());
        }

        Integer currentResumeCount = record.getResumeCount();
        record.setResumeCount(currentResumeCount == null ? 1 : currentResumeCount + 1);
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setUpdatedAt(LocalDateTime.now());
        runRepository.save(record);

        eventService.recordRunResumed(runId, null, "Resuming run, resume count: " + record.getResumeCount());

        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new InvalidStateException("Run has no selected system: " + runId);
        }
        
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new SystemNotFoundException(systemId));

        if (record.getPlanId() == null) {
            throw new InvalidStateException("Run has no plan: " + runId);
        }
        
        ExecutionPlan plan = planRepository.findByPlanId(record.getPlanId())
                .orElseThrow(() -> new PlanNotFoundException(": " + record.getPlanId()));

        // Restore execution context
        Map<String, Object> executionContext = new HashMap<>();
        Optional<Checkpoint> lastCheckpoint = checkpointService.getLastCheckpoint(record.getRunId());
        if (lastCheckpoint.isPresent()) {
            Map<String, Object> restored = checkpointService.restoreContext(lastCheckpoint.get());
            if (restored != null) {
                executionContext = restored;
            }
        }

        return continueExecutionFromCheckpoint(record, plan, system, executionContext);
    }

    private RunRecord continueExecutionFromCheckpoint(RunRecord record, ExecutionPlan plan, SystemManifest system, Map<String, Object> executionContext) {
        List<PlanStep> steps = plannerService.parseSteps(plan.getPlanJson());
        
        // Find the last successful step
        int lastSuccessfulStepIndex = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (PlanStep.STATUS_SUCCEEDED.equals(steps.get(i).getStatus())) {
                lastSuccessfulStepIndex = i;
            }
        }

        // Continue from the next step
        for (int i = lastSuccessfulStepIndex + 1; i < steps.size(); i++) {
            PlanStep step = steps.get(i);
            step.setStepIndex(i);
            
            if (!checkStepDependencies(step, steps, executionContext)) {
                log.warn("Step {} dependencies not met, skipping", step.getStepId());
                step.setStatus(PlanStep.STATUS_SKIPPED);
                continue;
            }

            record.setCurrentStep(step.getStepId());
            record.setCurrentStepIndex(i);
            record.setUpdatedAt(LocalDateTime.now());
            runRepository.save(record);

            boolean stepSuccess = executeStep(record, step, system, executionContext);
            
            if (!stepSuccess) {
                record.setStatus(RunRecord.STATUS_FAILED);
                record.setCurrentStep("failed_at_" + step.getStepId());
                record.setUpdatedAt(LocalDateTime.now());
                
                eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                
                return runRepository.save(record);
            }

            if (step.isRequiresReview() && step.getReviewStatus() == null) {
                return createApprovalForStep(record, step, system);
            }
        }

        // All steps completed
        record.setStatus(RunRecord.STATUS_SUCCEEDED);
        record.setOutcome(RunRecord.OUTCOME_COMPLETED);
        record.setCurrentStep("completed");
        record.setCompletedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordRunCompleted(record.getRunId(), RunRecord.OUTCOME_COMPLETED);
        
        return runRepository.save(record);
    }

    public boolean canResume(RunRecord record) {
        String status = record.getStatus();
        return RunRecord.STATUS_FAILED.equals(status) || 
               RunRecord.STATUS_PAUSED.equals(status);
    }

    // ==================== Query Methods ====================

    public Optional<RunRecord> getRun(String runId) {
        return runRepository.findByRunId(runId);
    }

    public List<RunRecord> listRuns(int limit) {
        int safeLimit = limit > 0 ? limit : 20;
        int boundedLimit = Math.min(safeLimit, 100);
        return runRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, boundedLimit));
    }

    public Optional<ExecutionPlan> getPlan(String planId) {
        return planRepository.findByPlanId(planId);
    }

    public List<ExecutionEvent> getEvents(String runId) {
        return eventRepository.findByRunIdOrderByTimestampAsc(runId);
    }

    public List<ExecutionEvent> getRecentEvents(String runId, int limit) {
        return eventRepository.findRecentEventsByRunId(runId, PageRequest.of(0, limit));
    }

    // ==================== Control Methods ====================

    @Transactional
    public RunRecord cancel(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (RunRecord.STATUS_SUCCEEDED.equals(record.getStatus()) || 
            RunRecord.STATUS_FAILED.equals(record.getStatus()) ||
            RunRecord.STATUS_CANCELLED.equals(record.getStatus())) {
            throw new InvalidStateException("Run cannot be cancelled: " + record.getStatus());
        }

        record.setStatus(RunRecord.STATUS_CANCELLED);
        record.setCurrentStep("cancelled");
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordEvent(runId, null, "RUN_CANCELLED", "Run cancelled by user");
        
        return runRepository.save(record);
    }

    @Transactional
    public RunRecord pause(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new RunNotFoundException(runId));

        if (!RunRecord.STATUS_RUNNING.equals(record.getStatus())) {
            throw new InvalidStateException("Run is not running: " + record.getStatus());
        }

        record.setStatus(RunRecord.STATUS_PAUSED);
        record.setCurrentStep("paused");
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordEvent(runId, null, "RUN_PAUSED", "Run paused by user");
        
        return runRepository.save(record);
    }

    // ==================== Statistics ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getRunStatistics(String runId) {
        Map<String, Object> stats = new HashMap<>();
        
        Optional<RunRecord> recordOpt = runRepository.findByRunId(runId);
        if (recordOpt.isEmpty()) {
            return stats;
        }
        
        RunRecord record = recordOpt.get();
        stats.put("runId", runId);
        stats.put("status", record.getStatus());
        stats.put("currentStep", record.getCurrentStep());
        stats.put("currentStepIndex", record.getCurrentStepIndex());
        stats.put("totalSteps", record.getTotalSteps());
        stats.put("resumeCount", record.getResumeCount());
        stats.put("createdAt", record.getCreatedAt());
        stats.put("updatedAt", record.getUpdatedAt());
        
        if (record.getPlanId() != null) {
            Optional<ExecutionPlan> planOpt = planRepository.findByPlanId(record.getPlanId());
            if (planOpt.isPresent()) {
                ExecutionPlan plan = planOpt.get();
                stats.put("planStatus", plan.getStatus());
                stats.put("completedSteps", plan.getCompletedSteps());
                stats.put("failedSteps", plan.getFailedSteps());
            }
        }
        
        long eventCount = eventRepository.countByRunId(runId);
        stats.put("eventCount", eventCount);
        
        return stats;
    }
}