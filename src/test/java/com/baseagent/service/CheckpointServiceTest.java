package com.baseagent.service;

import com.baseagent.model.Checkpoint;
import com.baseagent.model.PlanStep;
import com.baseagent.repository.CheckpointRepository;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CheckpointService Unit Tests")
class CheckpointServiceTest {

    @InjectMocks
    private CheckpointService checkpointService;

    @Mock
    private CheckpointRepository checkpointRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private PlanStep testStep;
    private Map<String, Object> testContext;

    @BeforeEach
    void setUp() {
        testStep = PlanStep.builder()
                .stepId("step_1")
                .systemId("test-system")
                .action("execute")
                .status(PlanStep.STATUS_RUNNING)
                .input(Map.of("user_input", "test input"))
                .outputRef("ref_1")
                .stepIndex(0)
                .build();

        testContext = new HashMap<>();
        testContext.put("key1", "value1");
        testContext.put("key2", 123);
    }

    // ==================== saveCheckpoint tests ====================

    @Test
    @DisplayName("saveCheckpoint should create new checkpoint when hash does not exist")
    void saveCheckpoint_shouldCreateNewCheckpoint_whenHashNotExists() {
        // Given
        String runId = "run_001";
        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(false);
        when(checkpointRepository.save(any(Checkpoint.class))).thenAnswer(invocation -> {
            Checkpoint cp = invocation.getArgument(0);
            cp.setId(1L);
            return cp;
        });

        // When
        Checkpoint result = checkpointService.saveCheckpoint(runId, testStep, testContext);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunId()).isEqualTo(runId);
        assertThat(result.getStepId()).isEqualTo("step_1");
        verify(checkpointRepository).save(any(Checkpoint.class));
    }

    @Test
    @DisplayName("saveCheckpoint should return existing checkpoint when hash exists")
    void saveCheckpoint_shouldReturnExistingCheckpoint_whenHashExists() {
        // Given
        String runId = "run_001";
        Checkpoint existingCheckpoint = TestDataFactory.createCheckpoint(runId, "step_1");

        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(true);
        when(checkpointRepository.findByRunIdAndStepId(runId, "step_1")).thenReturn(Optional.of(existingCheckpoint));

        // When
        Checkpoint result = checkpointService.saveCheckpoint(runId, testStep, testContext);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(existingCheckpoint.getId());
        verify(checkpointRepository, never()).save(any());
    }

    @Test
    @DisplayName("saveCheckpoint should throw when hash exists but checkpoint not found")
    void saveCheckpoint_shouldThrow_whenHashExistsButCheckpointNotFound() {
        // Given
        String runId = "run_001";
        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(true);
        when(checkpointRepository.findByRunIdAndStepId(runId, "step_1")).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> checkpointService.saveCheckpoint(runId, testStep, testContext))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Checkpoint not found");
    }

    @Test
    @DisplayName("saveCheckpoint should extract stepIndex from input when available")
    void saveCheckpoint_shouldExtractStepIndex_fromInput() {
        // Given
        String runId = "run_001";
        PlanStep stepWithIndex = PlanStep.builder()
                .stepId("step_2")
                .systemId("test-system")
                .action("execute")
                .status(PlanStep.STATUS_RUNNING)
                .input(Map.of("user_input", "test", "stepIndex", 5))
                .outputRef("ref_2")
                .build();

        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(false);
        when(checkpointRepository.save(any(Checkpoint.class))).thenAnswer(invocation -> {
            Checkpoint cp = invocation.getArgument(0);
            cp.setId(1L);
            return cp;
        });

        // When
        Checkpoint result = checkpointService.saveCheckpoint(runId, stepWithIndex, testContext);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStepIndex()).isEqualTo(5);
    }

    @Test
    @DisplayName("saveCheckpoint should use default stepIndex when not in input")
    void saveCheckpoint_shouldUseDefaultStepIndex_whenNotInInput() {
        // Given
        String runId = "run_001";
        // testStep has no stepIndex in input
        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(false);
        when(checkpointRepository.save(any(Checkpoint.class))).thenAnswer(invocation -> {
            Checkpoint cp = invocation.getArgument(0);
            cp.setId(1L);
            return cp;
        });

        // When
        Checkpoint result = checkpointService.saveCheckpoint(runId, testStep, testContext);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStepIndex()).isEqualTo(0);
    }

    @Test
    @DisplayName("saveCheckpoint should handle null input in step")
    void saveCheckpoint_shouldHandleNullInput_inStep() {
        // Given
        String runId = "run_001";
        PlanStep stepWithNullInput = PlanStep.builder()
                .stepId("step_3")
                .systemId("test-system")
                .action("execute")
                .status(PlanStep.STATUS_RUNNING)
                .input(null)
                .outputRef("ref_3")
                .build();

        when(checkpointRepository.existsByCheckpointHash(any())).thenReturn(false);
        when(checkpointRepository.save(any(Checkpoint.class))).thenAnswer(invocation -> {
            Checkpoint cp = invocation.getArgument(0);
            cp.setId(1L);
            return cp;
        });

        // When
        Checkpoint result = checkpointService.saveCheckpoint(runId, stepWithNullInput, testContext);

        // Then
        assertThat(result).isNotNull();
        verify(checkpointRepository).save(any(Checkpoint.class));
    }

    // ==================== getLastCheckpoint tests ====================

    @Test
    @DisplayName("getLastCheckpoint should return checkpoint when exists")
    void getLastCheckpoint_shouldReturnCheckpoint_whenExists() {
        // Given
        String runId = "run_001";
        Checkpoint expected = TestDataFactory.createCheckpoint(runId, "step_1");
        when(checkpointRepository.findFirstByRunIdOrderByStepIndexDesc(runId)).thenReturn(Optional.of(expected));

        // When
        Optional<Checkpoint> result = checkpointService.getLastCheckpoint(runId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getStepId()).isEqualTo("step_1");
    }

    @Test
    @DisplayName("getLastCheckpoint should return empty when no checkpoint")
    void getLastCheckpoint_shouldReturnEmpty_whenNoCheckpoint() {
        // Given
        String runId = "run_001";
        when(checkpointRepository.findFirstByRunIdOrderByStepIndexDesc(runId)).thenReturn(Optional.empty());

        // When
        Optional<Checkpoint> result = checkpointService.getLastCheckpoint(runId);

        // Then
        assertThat(result).isEmpty();
    }

    // ==================== restoreContext tests ====================

    @Test
    @DisplayName("restoreContext should return context when valid JSON")
    void restoreContext_shouldReturnContext_whenValidJson() {
        // Given
        Checkpoint checkpoint = Checkpoint.builder()
                .id(1L)
                .runId("run_001")
                .stepId("step_1")
                .executionContext("{\"key1\":\"value1\",\"key2\":123}")
                .build();

        // When
        Map<String, Object> result = checkpointService.restoreContext(checkpoint);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.get("key1")).isEqualTo("value1");
        assertThat(result.get("key2")).isEqualTo(123);
    }

    @Test
    @DisplayName("restoreContext should return empty map when JSON is invalid")
    void restoreContext_shouldReturnEmptyMap_whenJsonInvalid() {
        // Given
        Checkpoint checkpoint = Checkpoint.builder()
                .id(1L)
                .runId("run_001")
                .stepId("step_1")
                .executionContext("invalid json {")
                .build();

        // When
        Map<String, Object> result = checkpointService.restoreContext(checkpoint);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("restoreContext should return empty map when context is null")
    void restoreContext_shouldReturnEmptyMap_whenContextNull() {
        // Given
        Checkpoint checkpoint = Checkpoint.builder()
                .id(1L)
                .runId("run_001")
                .stepId("step_1")
                .executionContext(null)
                .build();

        // When
        Map<String, Object> result = checkpointService.restoreContext(checkpoint);

        // Then
        assertThat(result).isEmpty();
    }

    // ==================== getCheckpointsByRunId tests ====================

    @Test
    @DisplayName("getCheckpointsByRunId should return list of checkpoints")
    void getCheckpointsByRunId_shouldReturnList() {
        // Given
        String runId = "run_001";
        List<Checkpoint> checkpoints = List.of(
                TestDataFactory.createCheckpoint(runId, "step_1"),
                TestDataFactory.createCheckpoint(runId, "step_2")
        );
        when(checkpointRepository.findByRunIdOrderByStepIndexAsc(runId)).thenReturn(checkpoints);

        // When
        List<Checkpoint> result = checkpointService.getCheckpointsByRunId(runId);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("getCheckpointsByRunId should return empty list when no checkpoints")
    void getCheckpointsByRunId_shouldReturnEmptyList() {
        // Given
        String runId = "run_001";
        when(checkpointRepository.findByRunIdOrderByStepIndexAsc(runId)).thenReturn(List.of());

        // When
        List<Checkpoint> result = checkpointService.getCheckpointsByRunId(runId);

        // Then
        assertThat(result).isEmpty();
    }
}
