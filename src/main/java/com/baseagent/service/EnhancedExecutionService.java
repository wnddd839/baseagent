package com.baseagent.service;

import com.baseagent.executor.HttpExecutor;
import com.baseagent.model.*;
import com.baseagent.repository.ApprovalRepository;
import com.baseagent.repository.PlanRepository;
import com.baseagent.repository.RunRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class EnhancedExecutionService {

    @Autowired
    private RunRepository runRepository;

    @Autowired
    private ApprovalRepository approvalRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private SystemRegistryService systemRegistry;

    @Autowired
    private PolicyService policyService;

    @Autowired
    private HttpExecutor httpExecutor;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CheckpointService checkpointService;

    @Autowired
    private PlannerService plannerService;

    @Autowired
    private EventService eventService;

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
        
        // Record event
        eventService.recordRunCreated(runId, userInput);
        
        log.info("Created run: {}", runId);
        return savedRecord;
    }

    @Transactional
    public RunRecord executeRun(String runId, String selectedSystemId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        // Get system manifest
        SystemManifest system = systemRegistry.getSystem(selectedSystemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found: " + selectedSystemId));

        // Update record
        record.setSelectedSystem(selectedSystemId);
        record.setStatus(RunRecord.STATUS_PLANNING);
        record.setUpdatedAt(LocalDateTime.now());
        runRepository.save(record);

        // Record event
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

            // Record plan created event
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
        // Check system-level approval requirement
        if (policyService.requiresApproval(system)) {
            return true;
        }
        
        // Check if any step requires review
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

    @Transactional
    public RunRecord executePlan(RunRecord record, ExecutionPlan plan, SystemManifest system) {
        try {
            log.info("Starting plan execution: runId={}, planId={}", record.getRunId(), plan.getPlanId());

            record.setStatus(RunRecord.STATUS_RUNNING);
            record.setStartedAt(LocalDateTime.now());
            record.setCurrentStepIndex(0);
            record.setUpdatedAt(LocalDateTime.now());
            runRepository.save(record);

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
                    
                    eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                    
                    return runRepository.save(record);
                }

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
            
            eventService.recordRunCompleted(record.getRunId(), RunRecord.OUTCOME_COMPLETED);
            
            log.info("Plan execution completed: runId={}", record.getRunId());
            return runRepository.save(record);

        } catch (Exception e) {
            log.error("Plan execution failed: runId={}, error={}", record.getRunId(), e.getMessage(), e);
            
            record.setStatus(RunRecord.STATUS_FAILED);
            record.setCurrentStep("failed");
            record.setUpdatedAt(LocalDateTime.now());
            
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
            
            // Execute via HTTP
            Map<String, Object> result = httpExecutor.execute(system.getEndpoint(), stepInput);
            
            if (result == null) {
                throw new IllegalStateException("HTTP execution failed: empty response");
            }
            
            if ("error".equals(String.valueOf(result.get("status")))) {
                String errorMessage = String.valueOf(result.get("error"));
                throw new IllegalStateException("HTTP execution failed: " + errorMessage);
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
        
        // Add step-specific input
        if (step.getInput() != null) {
            input.putAll(step.getInput());
        }
        
        // Add execution context
        input.put("context", executionContext);
        
        // Add step metadata
        input.put("step_id", step.getStepId());
        input.put("action", step.getAction());
        
        return input;
    }

    private RunRecord createApprovalForStep(RunRecord record, PlanStep step, SystemManifest system) {
        String approvalId = "apv_" + UUID.randomUUID().toString().substring(0, 8);
        
        ApprovalRequest approvalRequest = ApprovalRequest.builder()
                .approvalId(approvalId)
                .runId(record.getRunId())
                .stepId(step.getStepId())
                .status(ApprovalRequest.STATUS_PENDING)
                .reason(step.getReviewReason() != null ? step.getReviewReason() : "Step output requires review")
                .build();
        
        approvalRepository.save(approvalRequest);

        record.setStatus(RunRecord.STATUS_AWAITING_REVIEW);
        record.setPendingApprovalId(approvalId);
        record.setCurrentStep("awaiting_review_" + step.getStepId());
        record.setUpdatedAt(LocalDateTime.now());
        
        step.setStatus(PlanStep.STATUS_AWAITING_REVIEW);
        step.setApprovalId(approvalId);
        
        eventService.recordStepAwaitingApproval(record.getRunId(), step.getStepId(), approvalId, 
            step.getReviewReason() != null ? step.getReviewReason() : "Step output requires review");
        
        return runRepository.save(record);
    }

    @Transactional
    public RunRecord approve(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        String approvalId = record.getPendingApprovalId();
        if (approvalId == null) {
            throw new IllegalArgumentException("No pending approval for run: " + runId);
        }

        ApprovalRequest approvalRequest = approvalRepository.findByApprovalId(approvalId)
                .orElseThrow(() -> new IllegalArgumentException("Approval request not found: " + approvalId));

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus()) && 
            !RunRecord.STATUS_AWAITING_REVIEW.equals(record.getStatus())) {
            throw new IllegalStateException("Run is not awaiting approval or review: " + record.getStatus());
        }
        
        if (!ApprovalRequest.STATUS_PENDING.equals(approvalRequest.getStatus())) {
            throw new IllegalStateException("Approval request is not pending: " + approvalRequest.getStatus());
        }

        // Update approval request
        approvalRequest.setStatus(ApprovalRequest.STATUS_APPROVED);
        approvalRequest.setResolvedAt(LocalDateTime.now());
        approvalRepository.save(approvalRequest);

        log.info("Approved run: runId={}, approvalId={}", runId, approvalId);
        eventService.recordEvent(runId, approvalRequest.getStepId(), ExecutionEvent.EVENT_RUN_APPROVED, 
            "Approval granted for: " + approvalId);

        // Resume execution
        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new IllegalStateException("Run has no selected system: " + runId);
        }
        
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found: " + systemId));

        // Get the plan
        if (record.getPlanId() == null) {
            throw new IllegalStateException("Run has no plan: " + runId);
        }
        
        ExecutionPlan plan = planRepository.findByPlanId(record.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + record.getPlanId()));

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
        
        // Find the next step to execute
        int currentStepIndex = record.getCurrentStepIndex();
        Map<String, Object> executionContext = new HashMap<>();
        
        // Restore execution context from checkpoints
        Optional<Checkpoint> lastCheckpoint = checkpointService.getLastCheckpoint(record.getRunId());
        if (lastCheckpoint.isPresent()) {
            Map<String, Object> restored = checkpointService.restoreContext(lastCheckpoint.get());
            if (restored != null) {
                executionContext = restored;
            }
        }
        
        // Continue executing remaining steps
        for (int i = currentStepIndex + 1; i < steps.size(); i++) {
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
                record.setStatus(RunRecord.STATUS_FAILED);
                record.setCurrentStep("failed_at_" + step.getStepId());
                record.setUpdatedAt(LocalDateTime.now());
                
                eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                
                return runRepository.save(record);
            }

            // Check if step requires review after execution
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
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        if (!RunRecord.STATUS_AWAITING_APPROVAL.equals(record.getStatus()) && 
            !RunRecord.STATUS_AWAITING_REVIEW.equals(record.getStatus())) {
            throw new IllegalStateException("Run is not awaiting approval or review: " + record.getStatus());
        }

        // Update approval request
        if (record.getPendingApprovalId() != null) {
            approvalRepository.findByApprovalId(record.getPendingApprovalId())
                .ifPresent(ar -> {
                    ar.setStatus(ApprovalRequest.STATUS_REJECTED);
                    ar.setResolvedAt(LocalDateTime.now());
                    approvalRepository.save(ar);
                });
        }

        log.info("Rejected run: runId={}, approvalId={}", runId, record.getPendingApprovalId());
        eventService.recordEvent(runId, null, ExecutionEvent.EVENT_RUN_REJECTED, 
            "Approval rejected for: " + record.getPendingApprovalId());

        // Update run record
        record.setStatus(RunRecord.STATUS_FAILED);
        record.setOutcome(RunRecord.OUTCOME_DENIED);
        record.setCurrentStep("rejected");
        record.setPendingApprovalId(null);
        record.setUpdatedAt(LocalDateTime.now());

        return runRepository.save(record);
    }

    @Transactional
    public RunRecord resume(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        if (!canResume(record)) {
            throw new IllegalStateException("Run cannot be resumed: " + record.getStatus());
        }

        // Increment resume count
        Integer currentResumeCount = record.getResumeCount();
        record.setResumeCount(currentResumeCount == null ? 1 : currentResumeCount + 1);
        record.setStatus(RunRecord.STATUS_RUNNING);
        record.setUpdatedAt(LocalDateTime.now());
        runRepository.save(record);

        eventService.recordEvent(runId, null, ExecutionEvent.EVENT_RUN_RESUMED, 
            "Resuming run, resume count: " + record.getResumeCount());

        String systemId = record.getSelectedSystem();
        if (systemId == null || systemId.isBlank()) {
            throw new IllegalStateException("Run has no selected system: " + runId);
        }
        
        SystemManifest system = systemRegistry.getSystem(systemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found: " + systemId));

        // Get the plan
        if (record.getPlanId() == null) {
            throw new IllegalStateException("Run has no plan: " + runId);
        }
        
        ExecutionPlan plan = planRepository.findByPlanId(record.getPlanId())
                .orElseThrow(() -> new IllegalArgumentException("Plan not found: " + record.getPlanId()));

        // Restore execution context
        Map<String, Object> executionContext = new HashMap<>();
        Optional<Checkpoint> lastCheckpoint = checkpointService.getLastCheckpoint(record.getRunId());
        if (lastCheckpoint.isPresent()) {
            Map<String, Object> restored = checkpointService.restoreContext(lastCheckpoint.get());
            if (restored != null) {
                executionContext = restored;
            }
        }

        // Continue execution from the last checkpoint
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
                record.setStatus(RunRecord.STATUS_FAILED);
                record.setCurrentStep("failed_at_" + step.getStepId());
                record.setUpdatedAt(LocalDateTime.now());
                
                eventService.recordRunFailed(record.getRunId(), "Step failed: " + step.getStepId());
                
                return runRepository.save(record);
            }

            // Check if step requires review after execution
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
    public RunRecord cancel(String runId) {
        RunRecord record = runRepository.findByRunId(runId)
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        if (RunRecord.STATUS_SUCCEEDED.equals(record.getStatus()) || 
            RunRecord.STATUS_FAILED.equals(record.getStatus()) ||
            RunRecord.STATUS_CANCELLED.equals(record.getStatus())) {
            throw new IllegalStateException("Run cannot be cancelled: " + record.getStatus());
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
                .orElseThrow(() -> new IllegalArgumentException("Run not found: " + runId));

        if (!RunRecord.STATUS_RUNNING.equals(record.getStatus())) {
            throw new IllegalStateException("Run is not running: " + record.getStatus());
        }

        record.setStatus(RunRecord.STATUS_PAUSED);
        record.setCurrentStep("paused");
        record.setUpdatedAt(LocalDateTime.now());
        
        eventService.recordEvent(runId, null, "RUN_PAUSED", "Run paused by user");
        
        return runRepository.save(record);
    }
}