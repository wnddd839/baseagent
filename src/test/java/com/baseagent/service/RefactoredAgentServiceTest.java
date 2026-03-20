package com.baseagent.service;

import com.baseagent.exception.RunNotFoundException;
import com.baseagent.exception.ApprovalException;
import com.baseagent.exception.InvalidStateException;
import com.baseagent.exception.SystemNotFoundException;
import com.baseagent.executor.HttpExecutor;
import com.baseagent.executor.SystemExecutor;
import com.baseagent.executor.SystemExecutorRegistry;
import com.baseagent.model.*;
import com.baseagent.repository.*;
import com.baseagent.util.TestDataFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RefactoredAgentService Unit Tests")
class RefactoredAgentServiceTest {

    @InjectMocks
    private RefactoredAgentService agentService;

    @Mock
    private RunRepository runRepository;

    @Mock
    private PlanRepository planRepository;

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private CheckpointRepository checkpointRepository;

    @Mock
    private ExecutionEventRepository eventRepository;

    @Mock
    private SystemRegistryService systemRegistry;

    @Mock
    private EnhancedPlannerService plannerService;

    @Mock
    private EnhancedPolicyService policyService;

    @Mock
    private EventService eventService;

    @Mock
    private CheckpointService checkpointService;

    @Mock
    private HttpExecutor httpExecutor;

    @Mock
    private SystemExecutorRegistry executorRegistry;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private RunRecord testRunRecord;
    private SystemManifest testSystem;
    private ExecutionPlan testPlan;

    @BeforeEach
    void setUp() {
        testRunRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_CREATED);
        testSystem = TestDataFactory.createSystemManifest("test-system");
        testPlan = TestDataFactory.createExecutionPlan("plan_001", "run_001");
    }

    @Test
    @DisplayName("createRun should create and return new RunRecord")
    void createRun_shouldCreateAndReturnNewRunRecord() {
        // Given
        String userInput = "test input";

        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> {
            RunRecord record = invocation.getArgument(0);
            record.setId(1L);
            return record;
        });

        // When
        RunRecord result = agentService.createRun(userInput);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunId()).startsWith("run_");
        assertThat(result.getUserInput()).isEqualTo(userInput);
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_CREATED);
        verify(runRepository).save(any(RunRecord.class));
        verify(eventService).recordRunCreated(anyString(), eq(userInput));
    }

    @Test
    @DisplayName("executeRun should throw exception when run not found")
    void executeRun_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";
        String systemId = "test-system";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.executeRun(runId, systemId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("executeRun should throw exception when system not found")
    void executeRun_shouldThrowException_whenSystemNotFound() {
        // Given
        String runId = "run_001";
        String systemId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.executeRun(runId, systemId))
            .isInstanceOf(SystemNotFoundException.class)
            .hasMessageContaining("System not found");
    }

    @Test
    @DisplayName("executeRun should create approval request when policy requires it")
    void executeRun_shouldCreateApprovalRequest_whenPolicyRequiresApproval() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";

        SystemManifest highRiskSystem = TestDataFactory.createSystemManifestWithRiskLevel(systemId, SystemManifest.RISK_HIGH);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(highRiskSystem));
        when(plannerService.plan(anyString(), anyString())).thenReturn(testPlan);
        when(planRepository.save(any(ExecutionPlan.class))).thenReturn(testPlan);
        when(policyService.requiresApproval(highRiskSystem)).thenReturn(true);
        when(approvalRepository.save(any(ApprovalRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = agentService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_AWAITING_APPROVAL);
        assertThat(result.getPendingApprovalId()).isNotNull();
        verify(approvalRepository).save(any(ApprovalRequest.class));
        verify(eventService).recordPlanCreated(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("executeRun should execute directly when approval not required")
    void executeRun_shouldExecuteDirectly_whenApprovalNotRequired() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));
        when(plannerService.plan(anyString(), anyString())).thenReturn(testPlan);
        when(plannerService.parseSteps(anyString())).thenReturn(List.of(TestDataFactory.createPlanStep("step_1", "test-system")));
        when(planRepository.save(any(ExecutionPlan.class))).thenReturn(testPlan);
        when(policyService.requiresApproval(testSystem)).thenReturn(false);
        // 没有找到执行器时会降级到 HttpExecutor
        when(executorRegistry.getBestExecutor(anyString())).thenReturn(null);
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);

        // When
        RunRecord result = agentService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(httpExecutor).execute(anyString(), any(Map.class));
        verify(eventService).recordRunCompleted(anyString(), anyString());
    }

    @Test
    @DisplayName("approve should throw exception when run not found")
    void approve_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.approve(runId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("approve should throw exception when no pending approval")
    void approve_shouldThrowException_whenNoPendingApproval() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_RUNNING);
        record.setPendingApprovalId(null);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));

        // When/Then
        assertThatThrownBy(() -> agentService.approve(runId))
            .isInstanceOf(ApprovalException.class)
            .hasMessageContaining("No pending approval");
    }

    @Test
    @DisplayName("approve should execute plan after approval")
    void approve_shouldExecutePlan_afterApproval() {
        // Given
        String runId = "run_001";
        String approvalId = "apv_001";

        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_AWAITING_APPROVAL);
        record.setPendingApprovalId(approvalId);
        record.setSelectedSystem("test-system");
        record.setPlanId("plan_001");

        ApprovalRequest approvalRequest = TestDataFactory.createApprovalRequest(approvalId, runId, ApprovalRequest.STATUS_PENDING);
        approvalRequest.setStatus(ApprovalRequest.STATUS_PENDING);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(approvalRepository.findByApprovalId(approvalId)).thenReturn(Optional.of(approvalRequest));
        when(systemRegistry.getSystem("test-system")).thenReturn(Optional.of(testSystem));
        when(planRepository.findByPlanId("plan_001")).thenReturn(Optional.of(testPlan));
        when(plannerService.parseSteps(anyString())).thenReturn(List.of(TestDataFactory.createPlanStep("step_1", "test-system")));
        // 没有找到执行器时会降级到 HttpExecutor
        when(executorRegistry.getBestExecutor(anyString())).thenReturn(null);
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(approvalRepository.save(any(ApprovalRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);

        // When
        RunRecord result = agentService.approve(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        assertThat(result.getPendingApprovalId()).isNull();
        verify(approvalRepository).save(any(ApprovalRequest.class));
        verify(eventService).recordRunApproved(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("reject should throw exception when run not found")
    void reject_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.reject(runId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("reject should throw exception when run not awaiting approval")
    void reject_shouldThrowException_whenRunNotAwaitingApproval() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_RUNNING);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));

        // When/Then
        assertThatThrownBy(() -> agentService.reject(runId))
            .isInstanceOf(InvalidStateException.class)
            .hasMessageContaining("not awaiting approval");
    }

    @Test
    @DisplayName("reject should update status to failed")
    void reject_shouldUpdateStatusToFailed() {
        // Given
        String runId = "run_001";
        String approvalId = "apv_001";

        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_AWAITING_APPROVAL);
        record.setPendingApprovalId(approvalId);

        ApprovalRequest approvalRequest = TestDataFactory.createApprovalRequest(approvalId, runId, ApprovalRequest.STATUS_PENDING);
        approvalRequest.setStatus(ApprovalRequest.STATUS_PENDING);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(approvalRepository.findByApprovalId(approvalId)).thenReturn(Optional.of(approvalRequest));
        when(approvalRepository.save(any(ApprovalRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = agentService.reject(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_FAILED);
        assertThat(result.getOutcome()).isEqualTo(RunRecord.OUTCOME_DENIED);
        assertThat(result.getPendingApprovalId()).isNull();
        verify(eventService).recordRunRejected(anyString(), isNull(), anyString());
    }

    @Test
    @DisplayName("resume should throw exception when run not found")
    void resume_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.resume(runId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("resume should throw exception when run cannot be resumed")
    void resume_shouldThrowException_whenRunCannotBeResumed() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_SUCCEEDED);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));

        // When/Then
        assertThatThrownBy(() -> agentService.resume(runId))
            .isInstanceOf(InvalidStateException.class)
            .hasMessageContaining("cannot be resumed");
    }

    @Test
    @DisplayName("resume should execute plan when run can be resumed")
    void resume_shouldExecutePlan_whenRunCanBeResumed() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_FAILED);
        record.setSelectedSystem("test-system");
        record.setPlanId("plan_001");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(systemRegistry.getSystem("test-system")).thenReturn(Optional.of(testSystem));
        when(planRepository.findByPlanId("plan_001")).thenReturn(Optional.of(testPlan));
        when(plannerService.parseSteps(anyString())).thenReturn(List.of(TestDataFactory.createPlanStep("step_1", "test-system")));
        // 没有找到执行器时会降级到 HttpExecutor
        when(executorRegistry.getBestExecutor(anyString())).thenReturn(null);
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);

        // When
        RunRecord result = agentService.resume(runId);

        // Then
        assertThat(result.getResumeCount()).isEqualTo(1);
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(eventService).recordRunResumed(anyString(), isNull(), anyString());
    }

    @Test
    @DisplayName("canResume should return true for failed status")
    void canResume_shouldReturnTrue_forFailedStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_FAILED);

        // When
        boolean result = agentService.canResume(record);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("canResume should return false for awaiting_approval status")
    void canResume_shouldReturnFalse_forAwaitingApprovalStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_AWAITING_APPROVAL);

        // When
        boolean result = agentService.canResume(record);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("canResume should return false for running status")
    void canResume_shouldReturnFalse_forRunningStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_RUNNING);

        // When
        boolean result = agentService.canResume(record);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("getRun should return run when found")
    void getRun_shouldReturnRun_whenFound() {
        // Given
        String runId = "run_001";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));

        // When
        Optional<RunRecord> result = agentService.getRun(runId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getRunId()).isEqualTo(runId);
    }

    @Test
    @DisplayName("listRuns should return limited results when limit > 0")
    void listRuns_shouldReturnLimitedResults_whenLimitPositive() {
        // Given
        List<RunRecord> runs = List.of(testRunRecord);

        when(runRepository.findAllByOrderByCreatedAtDesc(any(Pageable.class))).thenReturn(runs);

        // When
        List<RunRecord> result = agentService.listRuns(10);

        // Then
        assertThat(result).hasSize(1);
        verify(runRepository).findAllByOrderByCreatedAtDesc(any(Pageable.class));
    }

    @Test
    @DisplayName("cancel should throw exception when run not found")
    void cancel_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.cancel(runId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("cancel should update status to cancelled")
    void cancel_shouldUpdateStatusToCancelled() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_RUNNING);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = agentService.cancel(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_CANCELLED);
        verify(eventService).recordEvent(anyString(), isNull(), anyString(), anyString());
    }

    @Test
    @DisplayName("pause should throw exception when run not found")
    void pause_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> agentService.pause(runId))
            .isInstanceOf(RunNotFoundException.class)
            .hasMessageContaining("Run not found");
    }

    @Test
    @DisplayName("pause should update status to paused")
    void pause_shouldUpdateStatusToPaused() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_RUNNING);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = agentService.pause(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_PAUSED);
        verify(eventService).recordEvent(anyString(), isNull(), anyString(), anyString());
    }

    @Test
    @DisplayName("getRunStatistics should return statistics for existing run")
    void getRunStatistics_shouldReturnStatistics_forExistingRun() {
        // Given
        String runId = "run_001";
        RunRecord record = TestDataFactory.createRunRecord(runId, RunRecord.STATUS_RUNNING);
        record.setPlanId("plan_001");
        record.setCurrentStepIndex(1);
        record.setTotalSteps(3);
        record.setResumeCount(0);

        ExecutionPlan plan = TestDataFactory.createExecutionPlan("plan_001", runId);
        plan.setStatus(ExecutionPlan.STATUS_RUNNING);
        plan.setCompletedSteps(1);
        plan.setFailedSteps(0);

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(planRepository.findByPlanId("plan_001")).thenReturn(Optional.of(plan));
        when(eventRepository.countByRunId(runId)).thenReturn(5L);

        // When
        Map<String, Object> stats = agentService.getRunStatistics(runId);

        // Then
        assertThat(stats).isNotEmpty();
        assertThat(stats.get("runId")).isEqualTo(runId);
        assertThat(stats.get("status")).isEqualTo(RunRecord.STATUS_RUNNING);
        assertThat(stats.get("currentStepIndex")).isEqualTo(1);
        assertThat(stats.get("totalSteps")).isEqualTo(3);
        assertThat(stats.get("planStatus")).isEqualTo(ExecutionPlan.STATUS_RUNNING);
        assertThat(stats.get("completedSteps")).isEqualTo(1);
        assertThat(stats.get("eventCount")).isEqualTo(5L);
    }

    @Test
    @DisplayName("getRunStatistics should return empty map for non-existing run")
    void getRunStatistics_shouldReturnEmptyMap_forNonExistingRun() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When
        Map<String, Object> stats = agentService.getRunStatistics(runId);

        // Then
        assertThat(stats).isEmpty();
    }
}