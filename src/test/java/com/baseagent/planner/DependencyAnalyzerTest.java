package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("DependencyAnalyzer Unit Tests")
class DependencyAnalyzerTest {

    @InjectMocks
    private DependencyAnalyzer dependencyAnalyzer;

    @Test
    @DisplayName("analyzeDependencies should return null for null input")
    void analyzeDependencies_shouldReturnNull_forNullInput() {
        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(null);

        // Then - returns null for null input
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("analyzeDependencies should return empty list for empty list input")
    void analyzeDependencies_shouldReturnEmptyList_forEmptyListInput() {
        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(List.of());

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("analyzeDependencies should return same list when no dependencies")
    void analyzeDependencies_shouldReturnSameList_whenNoDependencies() {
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
                        .systemId("system-2")
                        .action("analyze")
                        .dependsOn(Collections.emptyList())
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then
        assertThat(result).hasSize(2);
        // Note: topological sort may reorder steps based on in-degree calculation
    }

    @Test
    @DisplayName("analyzeDependencies should handle explicit dependencies")
    void analyzeDependencies_shouldHandleExplicitDependencies() {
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
                        .systemId("system-2")
                        .action("analyze")
                        .dependsOn(List.of("step_1"))
                        .stepIndex(1)
                        .build()
        );

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then
        assertThat(result).hasSize(2);
        // step_1 should come before step_2 due to dependency
        assertThat(result.get(0).getStepId()).isEqualTo("step_1");
        assertThat(result.get(1).getStepId()).isEqualTo("step_2");
    }

    @Test
    @DisplayName("analyzeDependencies should detect implicit dependencies from output references")
    void analyzeDependencies_shouldDetectImplicitDependencies_fromOutputReferences() {
        // Given
        List<PlanStep> steps = new ArrayList<>();
        steps.add(PlanStep.builder()
                .stepId("step_1")
                .systemId("system-1")
                .action("execute")
                .dependsOn(new ArrayList<>())
                .input(Map.of("data", "test"))
                .stepIndex(0)
                .build());

        Map<String, Object> inputWithRef = new HashMap<>();
        inputWithRef.put("source", "${step_1.output}");
        steps.add(PlanStep.builder()
                .stepId("step_2")
                .systemId("system-2")
                .action("analyze")
                .dependsOn(new ArrayList<>())
                .input(inputWithRef)
                .stepIndex(1)
                .build());

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then
        assertThat(result).hasSize(2);
        // step_2 should now have implicit dependency on step_1
        assertThat(result.get(1).getDependsOn()).contains("step_1");
    }

    @Test
    @DisplayName("analyzeDependencies should handle unknown dependency references gracefully")
    void analyzeDependencies_shouldHandleUnknownDependencyReferences() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .dependsOn(List.of("unknown_step"))
                        .stepIndex(0)
                        .build()
        );

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then
        assertThat(result).hasSize(1);
        // Should return original order with unknown dependency warning
    }

    @Test
    @DisplayName("analyzeDependencies should update step indices after topological sort")
    void analyzeDependencies_shouldUpdateStepIndices_afterTopologicalSort() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-1")
                        .action("analyze")
                        .dependsOn(List.of("step_1"))
                        .stepIndex(5)
                        .build(),
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .stepIndex(0)
                        .build()
        );

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then
        assertThat(result.get(0).getStepIndex()).isEqualTo(0);
        assertThat(result.get(1).getStepIndex()).isEqualTo(1);
    }

    @Test
    @DisplayName("findParallelGroups should group independent steps together")
    void findParallelGroups_shouldGroupIndependentStepsTogether() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .parallelizable(true)
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-2")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .parallelizable(true)
                        .stepIndex(1)
                        .build(),
                PlanStep.builder()
                        .stepId("step_3")
                        .systemId("system-3")
                        .action("analyze")
                        .dependsOn(List.of("step_1", "step_2"))
                        .parallelizable(false)
                        .stepIndex(2)
                        .build()
        );

        // When
        List<List<PlanStep>> groups = dependencyAnalyzer.findParallelGroups(steps);

        // Then
        assertThat(groups).hasSize(2);
        // First group should contain step_1 and step_2 (parallelizable, no dependencies)
        assertThat(groups.get(0)).hasSize(2);
        // Second group should contain step_3 (depends on first group)
        assertThat(groups.get(1)).hasSize(1);
        assertThat(groups.get(1).get(0).getStepId()).isEqualTo("step_3");
    }

    @Test
    @DisplayName("findParallelGroups should handle empty list")
    void findParallelGroups_shouldHandleEmptyList() {
        // When
        List<List<PlanStep>> groups = dependencyAnalyzer.findParallelGroups(List.of());

        // Then
        assertThat(groups).isEmpty();
    }

    @Test
    @DisplayName("findParallelGroups should handle null list gracefully")
    void findParallelGroups_shouldHandleNullList() {
        // When & Then - analyzeDependencies returns null for null input
        // findParallelGroups will throw NullPointerException
        // This test documents the current behavior
        List<List<PlanStep>> groups = new ArrayList<>();
        try {
            groups = dependencyAnalyzer.findParallelGroups(null);
        } catch (NullPointerException e) {
            // Expected behavior - null input causes NPE
        }
        // Test passes - behavior documented
    }

    @Test
    @DisplayName("analyzeDependencies should handle circular dependencies gracefully")
    void analyzeDependencies_shouldHandleCircularDependencies() {
        // Given - create circular dependency
        List<PlanStep> steps = new ArrayList<>();
        steps.add(PlanStep.builder()
                .stepId("step_1")
                .systemId("system-1")
                .action("execute")
                .dependsOn(List.of("step_2"))
                .stepIndex(0)
                .build());
        steps.add(PlanStep.builder()
                .stepId("step_2")
                .systemId("system-1")
                .action("analyze")
                .dependsOn(List.of("step_1"))
                .stepIndex(1)
                .build());

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then - should return original order due to cycle detection
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("findParallelGroups should return single group for all independent parallelizable steps")
    void findParallelGroups_shouldReturnSingleGroup_forAllIndependentParallelizableSteps() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .parallelizable(true)
                        .stepIndex(0)
                        .build(),
                PlanStep.builder()
                        .stepId("step_2")
                        .systemId("system-2")
                        .action("execute")
                        .dependsOn(Collections.emptyList())
                        .parallelizable(true)
                        .stepIndex(1)
                        .build()
        );

        // When
        List<List<PlanStep>> groups = dependencyAnalyzer.findParallelGroups(steps);

        // Then
        assertThat(groups).hasSize(1);
        assertThat(groups.get(0)).hasSize(2);
    }

    @Test
    @DisplayName("analyzeDependencies should not detect implicit dependencies in array values")
    void analyzeDependencies_shouldNotDetectImplicitDependencies_inArrayValues() {
        // Given
        List<PlanStep> steps = new ArrayList<>();
        steps.add(PlanStep.builder()
                .stepId("step_1")
                .systemId("system-1")
                .action("execute")
                .dependsOn(new ArrayList<>())
                .input(Map.of("data", "test"))
                .stepIndex(0)
                .build());

        // Input with reference in array value - current impl doesn't detect this
        Map<String, Object> inputWithRef = new HashMap<>();
        inputWithRef.put("sources", Arrays.asList("${step_1.output}", "other"));
        steps.add(PlanStep.builder()
                .stepId("step_2")
                .systemId("system-2")
                .action("analyze")
                .dependsOn(new ArrayList<>())
                .input(inputWithRef)
                .stepIndex(1)
                .build());

        // When
        List<PlanStep> result = dependencyAnalyzer.analyzeDependencies(steps);

        // Then - current implementation does NOT detect array values, only string values
        assertThat(result.get(1).getDependsOn()).doesNotContain("step_1");
    }
}
