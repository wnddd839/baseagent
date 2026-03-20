package com.baseagent.service;

import com.baseagent.config.AgentProperties;
import com.baseagent.exception.RunNotFoundException;
import com.baseagent.exception.ApprovalException;
import com.baseagent.exception.InvalidStateException;
import com.baseagent.exception.SystemNotFoundException;
import com.baseagent.executor.HttpExecutor;
import com.baseagent.executor.SystemExecutorRegistry;
import com.baseagent.mcp.McpClient;
import com.baseagent.model.*;
import com.baseagent.repository.ApprovalRepository;
import com.baseagent.repository.PlanRepository;
import com.baseagent.repository.RunRepository;
import com.baseagent.service.CheckpointService;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ExecutionService Unit Tests")
class ExecutionServiceTest {

    @InjectMocks
    private ExecutionService executionService;

    @Mock
    private RunRepository runRepository;

    @Mock
    private ApprovalRepository approvalRepository;

    @Mock
    private PlanRepository planRepository;

    @Mock
    private SystemRegistryService systemRegistry;

    @Mock
    private PolicyService policyService;

    @Mock
    private HttpExecutor httpExecutor;

    @Mock
    private SystemExecutorRegistry executorRegistry;

    @Mock
    private CheckpointService checkpointService;

    @Mock
    private EventService eventService;

    @Mock
    private McpClient mcpClient;

    @Spy
    private AgentProperties agentProperties = new AgentProperties();

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private RunRecord testRunRecord;
    private SystemManifest testSystem;

    @BeforeEach
    void setUp() {
        testRunRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_CREATED);
        testSystem = TestDataFactory.createSystemManifest("test-system");
        agentProperties.getExecution().setMode("http");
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
        RunRecord result = executionService.createRun(userInput);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunId()).startsWith("run_");
        assertThat(result.getUserInput()).isEqualTo(userInput);
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_CREATED);
        verify(runRepository).save(any(RunRecord.class));
    }

    @Test
    @DisplayName("executeRun should throw exception when run not found")
    void executeRun_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";
        String systemId = "test-system";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> executionService.executeRun(runId, systemId))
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
        assertThatThrownBy(() -> executionService.executeRun(runId, systemId))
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
        when(policyService.requiresApproval(highRiskSystem)).thenReturn(true);
        when(approvalRepository.save(any(ApprovalRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_AWAITING_APPROVAL);
        assertThat(result.getPendingApprovalId()).isNotNull();
        verify(approvalRepository).save(any(ApprovalRequest.class));
    }

    @Test
    @DisplayName("executeRun should execute directly when approval not required")
    void executeRun_shouldExecuteDirectly_whenApprovalNotRequired() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));
        when(policyService.requiresApproval(testSystem)).thenReturn(false);
        when(executorRegistry.getBestExecutor(systemId)).thenReturn(null);  // 没有SystemExecutor，回退到HTTP
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(eventService.recordStepStarted(anyString(), anyString(), anyString(), anyString())).thenReturn(null);
        when(eventService.recordStepCompleted(anyString(), anyString(), any(Map.class))).thenReturn(null);
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(httpExecutor).execute(anyString(), any(Map.class));
        verify(eventService).recordStepStarted(anyString(), anyString(), anyString(), anyString());
        verify(eventService).recordStepCompleted(anyString(), anyString(), any(Map.class));
    }

    @Test
    @DisplayName("executeRun should use HTTP path when execution mode is http")
    void executeRun_shouldUseHttpPath_whenExecutionModeHttp() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";
        agentProperties.getExecution().setMode("http");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));
        when(policyService.requiresApproval(testSystem)).thenReturn(false);
        when(executorRegistry.getBestExecutor(systemId)).thenReturn(null);
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(httpExecutor).execute(anyString(), any(Map.class));
        verify(mcpClient, never()).toolsCall(anyString(), anyString(), any(Map.class));
    }

    @Test
    @DisplayName("executeRun should use MCP path when execution mode is mcp")
    void executeRun_shouldUseMcpPath_whenExecutionModeMcp() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";
        agentProperties.getExecution().setMode("mcp");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));
        when(policyService.requiresApproval(testSystem)).thenReturn(false);
        when(mcpClient.toolsCall(anyString(), anyString(), any(Map.class)))
                .thenReturn(new HashMap<>(Map.of("status", "success", "output", "ok")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(mcpClient).toolsCall(anyString(), eq("execute"), any(Map.class));
        verify(httpExecutor, never()).execute(anyString(), any(Map.class));
    }

    @Test
    @DisplayName("executeRun should fallback to HTTP when hybrid mode MCP execution fails")
    void executeRun_shouldFallbackToHttp_whenHybridModeMcpFails() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";
        agentProperties.getExecution().setMode("hybrid");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(testRunRecord));
        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));
        when(policyService.requiresApproval(testSystem)).thenReturn(false);
        when(mcpClient.toolsCall(anyString(), anyString(), any(Map.class)))
                .thenReturn(new HashMap<>(Map.of("status", "error", "error", "mcp unavailable")));
        when(executorRegistry.getBestExecutor(systemId)).thenReturn(null);
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.executeRun(runId, systemId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(mcpClient).toolsCall(anyString(), eq("execute"), any(Map.class));
        verify(httpExecutor).execute(anyString(), any(Map.class));
    }

    @Test
    @DisplayName("approve should throw exception when run not found")
    void approve_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> executionService.approve(runId))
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
        assertThatThrownBy(() -> executionService.approve(runId))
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

        ApprovalRequest approvalRequest = TestDataFactory.createApprovalRequest(approvalId, runId, ApprovalRequest.STATUS_PENDING);
        approvalRequest.setStatus(ApprovalRequest.STATUS_PENDING);
        approvalRequest.setStepId("step_1");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(approvalRepository.findByApprovalId(approvalId)).thenReturn(Optional.of(approvalRequest));
        when(systemRegistry.getSystem("test-system")).thenReturn(Optional.of(testSystem));
        when(executorRegistry.getBestExecutor("test-system")).thenReturn(null);  // 没有SystemExecutor，回退到HTTP
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(eventService.recordStepStarted(anyString(), anyString(), anyString(), anyString())).thenReturn(null);
        when(eventService.recordStepCompleted(anyString(), anyString(), any(Map.class))).thenReturn(null);
        when(approvalRepository.save(any(ApprovalRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.approve(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        assertThat(result.getPendingApprovalId()).isNull();
        verify(approvalRepository).save(any(ApprovalRequest.class));
        verify(eventService).recordStepStarted(anyString(), anyString(), anyString(), anyString());
        verify(eventService).recordStepCompleted(anyString(), anyString(), any(Map.class));
    }

    @Test
    @DisplayName("reject should throw exception when run not found")
    void reject_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> executionService.reject(runId))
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
        assertThatThrownBy(() -> executionService.reject(runId))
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
        RunRecord result = executionService.reject(runId);

        // Then
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_FAILED);
        assertThat(result.getOutcome()).isEqualTo(RunRecord.OUTCOME_DENIED);
        assertThat(result.getPendingApprovalId()).isNull();
    }

    @Test
    @DisplayName("resume should throw exception when run not found")
    void resume_shouldThrowException_whenRunNotFound() {
        // Given
        String runId = "non-existent";

        when(runRepository.findByRunId(runId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> executionService.resume(runId))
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
        assertThatThrownBy(() -> executionService.resume(runId))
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
        record.setCurrentStep("step_1");

        when(runRepository.findByRunId(runId)).thenReturn(Optional.of(record));
        when(systemRegistry.getSystem("test-system")).thenReturn(Optional.of(testSystem));
        when(executorRegistry.getBestExecutor("test-system")).thenReturn(null);  // 没有SystemExecutor，回退到HTTP
        when(httpExecutor.execute(anyString(), any(Map.class))).thenReturn(new HashMap<>(Map.of("status", "success")));
        when(checkpointService.getLastCheckpoint(runId)).thenReturn(Optional.empty());
        when(checkpointService.saveCheckpoint(anyString(), any(PlanStep.class), any(Map.class))).thenReturn(null);
        when(eventService.recordStepStarted(anyString(), anyString(), anyString(), anyString())).thenReturn(null);
        when(eventService.recordStepCompleted(anyString(), anyString(), any(Map.class))).thenReturn(null);
        when(runRepository.save(any(RunRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        RunRecord result = executionService.resume(runId);

        // Then
        assertThat(result.getResumeCount()).isEqualTo(1);
        assertThat(result.getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
        verify(eventService).recordStepStarted(anyString(), anyString(), anyString(), anyString());
        verify(eventService).recordStepCompleted(anyString(), anyString(), any(Map.class));
    }

    @Test
    @DisplayName("canResume should return true for failed status")
    void canResume_shouldReturnTrue_forFailedStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_FAILED);

        // When
        boolean result = executionService.canResume(record);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("canResume should return false for awaiting_approval status")
    void canResume_shouldReturnFalse_forAwaitingApprovalStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_AWAITING_APPROVAL);

        // When
        boolean result = executionService.canResume(record);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("canResume should return false for running status")
    void canResume_shouldReturnFalse_forRunningStatus() {
        // Given
        RunRecord record = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_RUNNING);

        // When
        boolean result = executionService.canResume(record);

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
        Optional<RunRecord> result = executionService.getRun(runId);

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
        List<RunRecord> result = executionService.listRuns(10);

        // Then
        assertThat(result).hasSize(1);
        verify(runRepository).findAllByOrderByCreatedAtDesc(argThat(pageable ->
                pageable.getPageNumber() == 0 && pageable.getPageSize() == 10));
    }

    @Test
    @DisplayName("listRuns should return all results when limit <= 0")
    void listRuns_shouldReturnAllResults_whenLimitNotPositive() {
        // Given
        List<RunRecord> runs = List.of(testRunRecord);

        when(runRepository.findAllByOrderByCreatedAtDesc(any(Pageable.class))).thenReturn(runs);

        // When
        List<RunRecord> result = executionService.listRuns(0);

        // Then
        assertThat(result).hasSize(1);
        verify(runRepository).findAllByOrderByCreatedAtDesc(argThat(pageable ->
                pageable.getPageNumber() == 0 && pageable.getPageSize() == 20));
    }
}
