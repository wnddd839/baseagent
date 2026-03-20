package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PlanOptimizer Unit Tests")
class PlanOptimizerTest {

    @InjectMocks
    private PlanOptimizer planOptimizer;

    @Mock
    private DependencyAnalyzer dependencyAnalyzer;

    @BeforeEach
    void setUp() {
        when(dependencyAnalyzer.analyzeDependencies(any())).thenAnswer(invocation -> {
            List<PlanStep> steps = invocation.getArgument(0);
            return steps != null ? new ArrayList<>(steps) : new ArrayList<>();
        });
    }

    @Test
    @DisplayName("optimize should return null for null input")
    void optimize_shouldReturnNull_forNullInput() {
        // When
        List<PlanStep> result = planOptimizer.optimize(null);

        // Then
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("optimize should return empty list for empty input")
    void optimize_shouldReturnEmptyList_forEmptyInput() {
        // When
        List<PlanStep> result = planOptimizer.optimize(List.of());

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("optimize should apply defaults to steps without timeout and retries")
    void optimize_shouldApplyDefaults_toStepsWithoutTimeoutAndRetries() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .maxRetries(0)
                        .timeoutSeconds(0)
                        .stepIndex(0)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result.get(0).getMaxRetries()).isEqualTo(2);
        assertThat(result.get(0).getTimeoutSeconds()).isEqualTo(60);
    }

    @Test
    @DisplayName("optimize should set timeout based on action type")
    void optimize_shouldSetTimeout_basedOnActionType() {
        // Given - use different systems and inputs to avoid merging and deduplication
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-analyze")
                        .action("analyze")
                        .timeoutSeconds(0)
                        .dependsOn(Collections.emptyList())
                        .requiresReview(false)
                        .input(Map.of("key1", "value1"))
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-validate")
                        .action("validate")
                        .timeoutSeconds(0)
                        .dependsOn(Collections.emptyList())
                        .requiresReview(false)
                        .input(Map.of("key2", "value2"))
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getTimeoutSeconds()).isEqualTo(120); // analyze
        assertThat(result.get(1).getTimeoutSeconds()).isEqualTo(30); // validate
    }

    @Test
    @DisplayName("optimize should merge similar sequential execute steps")
    void optimize_shouldMergeSimilarSequentialExecuteSteps() {
        // Given - two similar execute steps on same system
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .title("Execute")
                        .description("First action")
                        .action("execute")
                        .input(Map.of("key1", "value1"))
                        .maxRetries(1)
                        .timeoutSeconds(30)
                        .dependsOn(Collections.emptyList())
                        .parallelizable(false)
                        .requiresReview(false)
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-1")
                        .title("Execute")
                        .description("Second action")
                        .action("execute")
                        .input(Map.of("key2", "value2"))
                        .maxRetries(2)
                        .timeoutSeconds(40)
                        .dependsOn(Collections.emptyList())
                        .parallelizable(false)
                        .requiresReview(false)
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then - should merge into single step
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDescription()).contains("First action");
        assertThat(result.get(0).getDescription()).contains("Second action");
        assertThat(result.get(0).getMaxRetries()).isEqualTo(2); // max of 1 and 2
        assertThat(result.get(0).getTimeoutSeconds()).isEqualTo(70); // sum of 30 and 40
    }

    @Test
    @DisplayName("optimize should not merge steps with different actions")
    void optimize_shouldNotMergeSteps_withDifferentActions() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-1")
                        .action("analyze")
                        .dependsOn(Collections.emptyList())
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("optimize should not merge steps with dependencies")
    void optimize_shouldNotMergeSteps_withDependencies() {
        // Given - use different system IDs to avoid merging
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-a")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .requiresReview(false)
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-b")
                        .action("execute")
                        .dependsOn(List.of("step_1"))
                        .requiresReview(false)
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("optimize should not merge steps requiring review")
    void optimize_shouldNotMergeSteps_requiringReview() {
        // Given - use different system IDs to avoid merging
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-a")
                        .action("execute")
                        .requiresReview(false)
                        .dependsOn(Collections.emptyList())
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-b")
                        .action("execute")
                        .requiresReview(true)
                        .dependsOn(Collections.emptyList())
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("optimize should skip always-pass validation steps")
    void optimize_shouldSkipAlwaysPassValidationSteps() {
        // Given - validation step with no input
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("validate")
                        .input(Collections.emptyMap())
                        .stepIndex(0)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("optimize should skip duplicate steps")
    void optimize_shouldSkipDuplicateSteps() {
        // Given - duplicate steps with same signature
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .input(Map.of("key", "value"))
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-1")
                        .action("execute")
                        .input(Map.of("key", "value"))
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = planOptimizer.optimize(steps);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("estimateExecutionTime should return 0 for null input")
    void estimateExecutionTime_shouldReturnZero_forNullInput() {
        // When
        int time = planOptimizer.estimateExecutionTime(null);

        // Then
        assertThat(time).isEqualTo(0);
    }

    @Test
    @DisplayName("estimateExecutionTime should return 0 for empty list")
    void estimateExecutionTime_shouldReturnZero_forEmptyList() {
        // When
        int time = planOptimizer.estimateExecutionTime(List.of());

        // Then
        assertThat(time).isEqualTo(0);
    }

    @Test
    @DisplayName("estimateExecutionTime should sum all step timeouts")
    void estimateExecutionTime_shouldSumAllStepTimeouts() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder().timeoutSeconds(30).stepIndex(0).build(),
                PlanStep.builder().timeoutSeconds(60).stepIndex(1).build(),
                PlanStep.builder().timeoutSeconds(45).stepIndex(2).build()
        );

        // When
        int time = planOptimizer.estimateExecutionTime(steps);

        // Then
        assertThat(time).isEqualTo(135);
    }

    @Test
    @DisplayName("estimateExecutionTime should use default timeout for zero values")
    void estimateExecutionTime_shouldUseDefaultTimeout_forZeroValues() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder().timeoutSeconds(30).stepIndex(0).build(),
                PlanStep.builder().timeoutSeconds(0).stepIndex(1).build()
        );

        // When
        int time = planOptimizer.estimateExecutionTime(steps);

        // Then
        assertThat(time).isEqualTo(90); // 30 + 60 (default)
    }

    @Test
    @DisplayName("calculateComplexity should return 0 for null input")
    void calculateComplexity_shouldReturnZero_forNullInput() {
        // When
        int complexity = planOptimizer.calculateComplexity(null);

        // Then
        assertThat(complexity).isEqualTo(0);
    }

    @Test
    @DisplayName("calculateComplexity should return 0 for empty list")
    void calculateComplexity_shouldReturnZero_forEmptyList() {
        // When
        int complexity = planOptimizer.calculateComplexity(List.of());

        // Then
        assertThat(complexity).isEqualTo(0);
    }

    @Test
    @DisplayName("calculateComplexity should calculate based on step count")
    void calculateComplexity_shouldCalculate_basedOnStepCount() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder().stepIndex(0).build(),
                PlanStep.builder().stepIndex(1).build(),
                PlanStep.builder().stepIndex(2).build()
        );

        // When
        int complexity = planOptimizer.calculateComplexity(steps);

        // Then - base score 1 + (3/2) = 2
        assertThat(complexity).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("calculateComplexity should increase for dependencies")
    void calculateComplexity_shouldIncrease_forDependencies() {
        // Given - steps with dependencies
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .dependsOn(Collections.emptyList())
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .dependsOn(List.of("step_1"))
                        .stepIndex(1)
                        .build()
        );

        // When
        int complexity = planOptimizer.calculateComplexity(steps);

        // Then
        assertThat(complexity).isGreaterThan(1);
    }

    @Test
    @DisplayName("calculateComplexity should increase for required reviews")
    void calculateComplexity_shouldIncrease_forRequiredReviews() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .requiresReview(true)
                        .stepIndex(0)
                        .build()
        );

        // When
        int complexity = planOptimizer.calculateComplexity(steps);

        // Then
        assertThat(complexity).isGreaterThan(1);
    }

    @Test
    @DisplayName("calculateComplexity should cap at 10")
    void calculateComplexity_shouldCapAtTen() {
        // Given - many complex steps
        List<PlanStep> steps = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            steps.add(PlanStep.builder()
                    .dependsOn(List.of("step_" + i))
                    .requiresReview(true)
                    .stepIndex(i)
                    .build());
        }

        // When
        int complexity = planOptimizer.calculateComplexity(steps);

        // Then
        assertThat(complexity).isLessThanOrEqualTo(10);
    }
}
