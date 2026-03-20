package com.baseagent.controller;

import com.baseagent.dto.RunRequest;
import com.baseagent.dto.RunResponse;
import com.baseagent.model.RunRecord;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.ExecutionService;
import com.baseagent.service.PlannerService;
import com.baseagent.service.SystemRegistryService;
import com.baseagent.util.TestDataFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AgentController Unit Tests")
class AgentControllerTest {

    @InjectMocks
    private AgentController agentController;

    @Mock
    private ExecutionService executionService;

    @Mock
    private PlannerService plannerService;

    @Mock
    private SystemRegistryService systemRegistryService;

    private RunRecord testRunRecord;
    private SystemManifest testSystem;

    @BeforeEach
    void setUp() {
        testRunRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_SUCCEEDED);
        testSystem = TestDataFactory.createSystemManifest("test-system");
    }

    @Test
    @DisplayName("run should return success when system found")
    void run_shouldReturnSuccess_whenSystemFound() {
        // Given
        RunRequest request = RunRequest.builder()
                .prompt("test prompt")
                .build();

        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.of(testSystem));
        when(executionService.createRun(anyString())).thenReturn(testRunRecord);
        when(executionService.executeRun(anyString(), anyString())).thenReturn(testRunRecord);

        // When
        ResponseEntity<RunResponse> response = agentController.run(request);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
    }

    @Test
    @DisplayName("run should return bad request when no system found")
    void run_shouldReturnBadRequest_whenNoSystemFound() {
        // Given
        RunRequest request = RunRequest.builder()
                .prompt("unknown prompt")
                .build();

        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.empty());

        // When
        ResponseEntity<RunResponse> response = agentController.run(request);

        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo("error");
        assertThat(response.getBody().getOutcome()).isEqualTo("no_match");
    }

    @Test
    @DisplayName("getRun should return run when found")
    void getRun_shouldReturnRun_whenFound() {
        // Given
        when(executionService.getRun(anyString())).thenReturn(Optional.of(testRunRecord));

        // When
        ResponseEntity<RunResponse> response = agentController.getRun("run_001");

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getRunId()).isEqualTo("run_001");
    }

    @Test
    @DisplayName("getRun should return not found when run not found")
    void getRun_shouldReturnNotFound_whenRunNotFound() {
        // Given
        when(executionService.getRun(anyString())).thenReturn(Optional.empty());

        // When
        ResponseEntity<RunResponse> response = agentController.getRun("non-existent");

        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("approve should return approved run")
    void approve_shouldReturnApprovedRun() {
        // Given
        RunRecord approvedRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_SUCCEEDED);
        when(executionService.approve(anyString())).thenReturn(approvedRecord);

        // When
        ResponseEntity<RunResponse> response = agentController.approve("run_001");

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
    }

    @Test
    @DisplayName("reject should return rejected run")
    void reject_shouldReturnRejectedRun() {
        // Given
        RunRecord rejectedRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_FAILED);
        rejectedRecord.setOutcome(RunRecord.OUTCOME_DENIED);
        when(executionService.reject(anyString())).thenReturn(rejectedRecord);

        // When
        ResponseEntity<RunResponse> response = agentController.reject("run_001");

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(RunRecord.STATUS_FAILED);
        assertThat(response.getBody().getOutcome()).isEqualTo(RunRecord.OUTCOME_DENIED);
    }

    @Test
    @DisplayName("resume should return resumed run")
    void resume_shouldReturnResumedRun() {
        // Given
        RunRecord resumedRecord = TestDataFactory.createRunRecord("run_001", RunRecord.STATUS_SUCCEEDED);
        resumedRecord.setResumeCount(1);
        when(executionService.resume(anyString())).thenReturn(resumedRecord);

        // When
        ResponseEntity<RunResponse> response = agentController.resume("run_001");

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(RunRecord.STATUS_SUCCEEDED);
    }

    @Test
    @DisplayName("listRuns should return list of runs")
    void listRuns_shouldReturnListOfRuns() {
        // Given
        List<RunRecord> runs = List.of(testRunRecord);
        when(executionService.listRuns(anyInt())).thenReturn(runs);

        // When
        ResponseEntity<List<RunResponse>> response = agentController.listRuns(10);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
    }

    @Test
    @DisplayName("listSystems should return list of systems")
    void listSystems_shouldReturnListOfSystems() {
        // Given
        List<SystemManifest> systems = List.of(testSystem);
        when(systemRegistryService.getAllSystems()).thenReturn(systems);

        // When
        ResponseEntity<List<SystemManifest>> response = agentController.listSystems();

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
    }

    @Test
    @DisplayName("health should return UP status")
    void health_shouldReturnUpStatus() {
        // When
        ResponseEntity<?> response = agentController.health();

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
    }
}
