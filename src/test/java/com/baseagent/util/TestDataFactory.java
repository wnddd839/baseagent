package com.baseagent.util;

import com.baseagent.model.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class TestDataFactory {

    private TestDataFactory() {
        // Utility class
    }

    public static RunRecord createRunRecord(String runId, String status) {
        return RunRecord.builder()
            .id(1L)
            .runId(runId)
            .userInput("test input")
            .status(status)
            .selectedSystem("test-system")
            .outcome(RunRecord.OUTCOME_SELECTED)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
    }

    public static RunRecord createRunRecordWithId(Long id, String runId, String status) {
        return RunRecord.builder()
            .id(id)
            .runId(runId)
            .userInput("test input")
            .status(status)
            .selectedSystem("test-system")
            .outcome(RunRecord.OUTCOME_SELECTED)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
    }

    public static ApprovalRequest createApprovalRequest(String approvalId, String runId, String status) {
        return ApprovalRequest.builder()
            .id(1L)
            .approvalId(approvalId)
            .runId(runId)
            .stepId("step_1")
            .status(status)
            .requestedAt(LocalDateTime.now())
            .build();
    }

    public static ApprovalRequest createApprovalRequestWithId(Long id, String approvalId, String runId, String status) {
        return ApprovalRequest.builder()
            .id(id)
            .approvalId(approvalId)
            .runId(runId)
            .stepId("step_1")
            .status(status)
            .requestedAt(LocalDateTime.now())
            .build();
    }

    public static SystemManifest createSystemManifest(String id) {
        return SystemManifest.builder()
            .id(id)
            .name("Test System")
            .description("Test system description")
            .endpoint("http://localhost:8080/api/execute")
            .riskLevel(SystemManifest.RISK_LOW)
            .keywords(List.of("test", "demo"))
            .mode(SystemManifest.MODE_HTTP)
            .outputReviewRequired(false)
            .timeoutSeconds(30)
            .build();
    }

    public static SystemManifest createSystemManifestWithRiskLevel(String id, String riskLevel) {
        return SystemManifest.builder()
            .id(id)
            .name("Test System")
            .description("Test system description")
            .endpoint("http://localhost:8080/api/execute")
            .riskLevel(riskLevel)
            .keywords(List.of("test", "demo"))
            .mode(SystemManifest.MODE_HTTP)
            .outputReviewRequired(false)
            .timeoutSeconds(30)
            .build();
    }

    public static ExecutionPlan createExecutionPlan(String planId) {
        return ExecutionPlan.builder()
            .id(1L)
            .planId(planId)
            .runId("run_001")
            .goal("Test goal")
            .planJson("[{\"stepId\":\"step_1\",\"systemId\":\"test-system\",\"action\":\"execute\",\"status\":\"pending\"}]")
            .status(ExecutionPlan.STATUS_PENDING)
            .plannerName("test_planner")
            .plannerVersion("1.0")
            .integrationMode(ExecutionPlan.INTEGRATION_MODE_SINGLE_SYSTEM)
            .totalSteps(1)
            .completedSteps(0)
            .failedSteps(0)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
    }

    public static ExecutionPlan createExecutionPlan(String planId, String runId) {
        return ExecutionPlan.builder()
            .id(1L)
            .planId(planId)
            .runId(runId)
            .goal("Test goal")
            .planJson("[{\"stepId\":\"step_1\",\"systemId\":\"test-system\",\"action\":\"execute\",\"status\":\"pending\"}]")
            .status(ExecutionPlan.STATUS_PENDING)
            .plannerName("test_planner")
            .plannerVersion("1.0")
            .integrationMode(ExecutionPlan.INTEGRATION_MODE_SINGLE_SYSTEM)
            .totalSteps(1)
            .completedSteps(0)
            .failedSteps(0)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();
    }

    public static PlanStep createPlanStep(String stepId, String systemId) {
        return PlanStep.builder()
            .stepId(stepId)
            .title("Test Step")
            .description("Test step description")
            .systemId(systemId)
            .action("execute")
            .input(Map.of("user_input", "test input"))
            .stepIndex(0)
            .requiresReview(false)
            .maxRetries(3)
            .timeoutSeconds(300)
            .parallelizable(false)
            .status(PlanStep.STATUS_PENDING)
            .retryCount(0)
            .build();
    }

    public static PlanStep createPlanStepWithDependencies(String stepId, String systemId, List<String> dependsOn) {
        return PlanStep.builder()
            .stepId(stepId)
            .title("Test Step")
            .description("Test step description")
            .systemId(systemId)
            .action("execute")
            .input(Map.of("user_input", "test input"))
            .dependsOn(dependsOn)
            .stepIndex(0)
            .requiresReview(false)
            .maxRetries(3)
            .timeoutSeconds(300)
            .parallelizable(false)
            .status(PlanStep.STATUS_PENDING)
            .retryCount(0)
            .build();
    }

    public static ExecutionEvent createExecutionEvent(String eventId, String runId, String eventType) {
        return ExecutionEvent.builder()
            .id(1L)
            .eventId(eventId)
            .runId(runId)
            .stepId("step_1")
            .eventType(eventType)
            .eventData("{\"test\": \"data\"}")
            .severity(ExecutionEvent.SEVERITY_INFO)
            .timestamp(LocalDateTime.now())
            .build();
    }

    public static Checkpoint createCheckpoint(String runId, String stepId) {
        return Checkpoint.builder()
            .id(1L)
            .runId(runId)
            .stepId(stepId)
            .stepIndex(0)
            .stepStatus(PlanStep.STATUS_SUCCEEDED)
            .stepOutput("{\"result\": \"success\"}")
            .stepInput("{\"input\": \"test\"}")
            .executionContext("{\"context\": \"test\"}")
            .createdAt(LocalDateTime.now())
            .checkpointHash("test_hash")
            .build();
    }
}
