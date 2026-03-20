package com.baseagent.shell;

import com.baseagent.model.RunRecord;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.ExecutionService;
import com.baseagent.service.SystemRegistryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AgentShellCommands Unit Tests")
class AgentShellCommandsTest {

    @InjectMocks
    private AgentShellCommands shellCommands;

    @Mock
    private ExecutionService executionService;

    @Mock
    private SystemRegistryService systemRegistryService;

    private RunRecord testRunRecord;
    private SystemManifest testSystem;

    @BeforeEach
    void setUp() {
        testRunRecord = RunRecord.builder()
                .id(1L)
                .runId("run_001")
                .userInput("test input")
                .status(RunRecord.STATUS_SUCCEEDED)
                .selectedSystem("test-system")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        testSystem = SystemManifest.builder()
                .id("test-system")
                .name("Test System")
                .description("Test system")
                .riskLevel("low")
                .build();
    }

    @Test
    @DisplayName("run should return success message when system found")
    void run_shouldReturnSuccess_whenSystemFound() {
        // Given
        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.of(testSystem));
        when(executionService.createRun(anyString())).thenReturn(testRunRecord);
        when(executionService.executeRun(anyString(), anyString())).thenReturn(testRunRecord);

        // When
        String result = shellCommands.run("test prompt");

        // Then
        assertThat(result).contains("Task submitted");
        assertThat(result).contains("run_001");
        assertThat(result).contains("succeeded");
    }

    @Test
    @DisplayName("run should return error when no system found")
    void run_shouldReturnError_whenNoSystemFound() {
        // Given
        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.empty());

        // When
        String result = shellCommands.run("unknown prompt");

        // Then
        assertThat(result).contains("Error");
        assertThat(result).contains("No matching system found");
    }

    @Test
    @DisplayName("run should show pending approval when awaiting approval")
    void run_shouldShowPendingApproval_whenAwaitingApproval() {
        // Given
        RunRecord awaitingRecord = RunRecord.builder()
                .id(1L)
                .runId("run_001")
                .userInput("test input")
                .status(RunRecord.STATUS_AWAITING_APPROVAL)
                .selectedSystem("test-system")
                .pendingApprovalId("apv_001")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.of(testSystem));
        when(executionService.createRun(anyString())).thenReturn(awaitingRecord);
        when(executionService.executeRun(anyString(), anyString())).thenReturn(awaitingRecord);

        // When
        String result = shellCommands.run("test prompt");

        // Then
        assertThat(result).contains("awaiting_approval");
        assertThat(result).contains("apv_001");
    }

    @Test
    @DisplayName("run should return error on exception")
    void run_shouldReturnError_onException() {
        // Given
        when(systemRegistryService.selectSystem(anyString())).thenReturn(Optional.of(testSystem));
        when(executionService.createRun(anyString())).thenThrow(new RuntimeException("Database error"));

        // When
        String result = shellCommands.run("test prompt");

        // Then
        assertThat(result).contains("Error");
    }

    @Test
    @DisplayName("inspect should return run details when found")
    void inspect_shouldReturnRunDetails_whenFound() {
        // Given
        when(executionService.getRun("run_001")).thenReturn(Optional.of(testRunRecord));

        // When
        String result = shellCommands.inspect("run_001");

        // Then
        assertThat(result).contains("run_001");
        assertThat(result).contains("succeeded");
        assertThat(result).contains("test-system");
    }

    @Test
    @DisplayName("inspect should return not found message when run not found")
    void inspect_shouldReturnNotFound_whenRunNotFound() {
        // Given
        when(executionService.getRun("non-existent")).thenReturn(Optional.empty());

        // When
        String result = shellCommands.inspect("non-existent");

        // Then
        assertThat(result).contains("not found");
    }

    @Test
    @DisplayName("approve should return approved message")
    void approve_shouldReturnApprovedMessage() {
        // Given
        RunRecord approvedRecord = RunRecord.builder()
                .id(1L)
                .runId("run_001")
                .status(RunRecord.STATUS_SUCCEEDED)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        when(executionService.approve("run_001")).thenReturn(approvedRecord);

        // When
        String result = shellCommands.approve("run_001");

        // Then
        assertThat(result).contains("Approved");
        assertThat(result).contains("succeeded");
    }

    @Test
    @DisplayName("approve should return error on exception")
    void approve_shouldReturnError_onException() {
        // Given
        when(executionService.approve("run_001")).thenThrow(new RuntimeException("Approval failed"));

        // When
        String result = shellCommands.approve("run_001");

        // Then
        assertThat(result).contains("Error");
    }

    @Test
    @DisplayName("resume should return resumed message")
    void resume_shouldReturnResumedMessage() {
        // Given
        RunRecord resumedRecord = RunRecord.builder()
                .id(1L)
                .runId("run_001")
                .status(RunRecord.STATUS_SUCCEEDED)
                .resumeCount(1)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        when(executionService.resume("run_001")).thenReturn(resumedRecord);

        // When
        String result = shellCommands.resume("run_001");

        // Then
        assertThat(result).contains("Resumed");
        assertThat(result).contains("succeeded");
    }

    @Test
    @DisplayName("systems should return list of systems")
    void systems_shouldReturnListOfSystems() {
        // Given
        when(systemRegistryService.getAllSystems()).thenReturn(List.of(testSystem));

        // When
        String result = shellCommands.systems();

        // Then
        assertThat(result).contains("test-system");
        assertThat(result).contains("Test System");
    }

    @Test
    @DisplayName("systems should return empty message when no systems")
    void systems_shouldReturnEmptyMessage_whenNoSystems() {
        // Given
        when(systemRegistryService.getAllSystems()).thenReturn(List.of());

        // When
        String result = shellCommands.systems();

        // Then
        assertThat(result).contains("No systems");
    }

    @Test
    @DisplayName("list should return recent runs")
    void list_shouldReturnRecentRuns() {
        // Given
        when(executionService.listRuns(10)).thenReturn(List.of(testRunRecord));

        // When
        String result = shellCommands.list(10);

        // Then
        assertThat(result).contains("run_001");
        assertThat(result).contains("succeeded");
    }

    @Test
    @DisplayName("list should return empty message when no runs")
    void list_shouldReturnEmptyMessage_whenNoRuns() {
        // Given
        when(executionService.listRuns(10)).thenReturn(List.of());

        // When
        String result = shellCommands.list(10);

        // Then
        assertThat(result).contains("No runs");
    }
}
