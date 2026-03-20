package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PlanGenerationResponse Unit Tests")
class PlanGenerationResponseTest {

    @Test
    @DisplayName("builder should create instance with all fields")
    void builder_shouldCreateInstance_withAllFields() {
        // Given
        List<PlanStep> steps = List.of(
                PlanStep.builder()
                        .stepId("step_1")
                        .systemId("system-1")
                        .action("execute")
                        .status(PlanStep.STATUS_PENDING)
                        .stepIndex(0)
                        .build()
        );
        Map<String, Object> metadata = Map.of("key", "value");

        // When
        PlanGenerationResponse response = PlanGenerationResponse.builder()
                .planId("plan-123")
                .status(PlanGenerationResponse.STATUS_SUCCESS)
                .steps(steps)
                .errorMessage(null)
                .plannerType(PlanGenerationResponse.PLANNER_LLM)
                .metadata(metadata)
                .complexityScore(5)
                .dependenciesAnalyzed(true)
                .optimized(true)
                .build();

        // Then
        assertThat(response.getPlanId()).isEqualTo("plan-123");
        assertThat(response.getStatus()).isEqualTo(PlanGenerationResponse.STATUS_SUCCESS);
        assertThat(response.getSteps()).hasSize(1);
        assertThat(response.getSteps().get(0).getStepId()).isEqualTo("step_1");
        assertThat(response.getErrorMessage()).isNull();
        assertThat(response.getPlannerType()).isEqualTo(PlanGenerationResponse.PLANNER_LLM);
        assertThat(response.getMetadata()).isEqualTo(metadata);
        assertThat(response.getComplexityScore()).isEqualTo(5);
        assertThat(response.isDependenciesAnalyzed()).isTrue();
        assertThat(response.isOptimized()).isTrue();
    }

    @Test
    @DisplayName("no args constructor should create instance")
    void noArgsConstructor_shouldCreateInstance() {
        // When
        PlanGenerationResponse response = new PlanGenerationResponse();

        // Then
        assertThat(response).isNotNull();
    }

    @Test
    @DisplayName("all args constructor should create instance")
    void allArgsConstructor_shouldCreateInstance() {
        // Given
        List<PlanStep> steps = List.of(PlanStep.builder().stepId("s1").build());

        // When
        PlanGenerationResponse response = new PlanGenerationResponse(
                "plan-1", "success", steps, "error",
                "llm", Map.of(), 3, true, false
        );

        // Then
        assertThat(response.getPlanId()).isEqualTo("plan-1");
        assertThat(response.getStatus()).isEqualTo("success");
        assertThat(response.getSteps()).hasSize(1);
        assertThat(response.getErrorMessage()).isEqualTo("error");
        assertThat(response.getPlannerType()).isEqualTo("llm");
        assertThat(response.getComplexityScore()).isEqualTo(3);
        assertThat(response.isDependenciesAnalyzed()).isTrue();
        assertThat(response.isOptimized()).isFalse();
    }

    @Test
    @DisplayName("setters and getters should work correctly")
    void settersAndGetters_shouldWorkCorrectly() {
        // Given
        PlanGenerationResponse response = new PlanGenerationResponse();

        // When
        response.setPlanId("new-plan");
        response.setStatus("failed");
        response.setSteps(List.of(PlanStep.builder().stepId("s1").build()));
        response.setErrorMessage("Something went wrong");
        response.setPlannerType("simple");
        response.setMetadata(Map.of("meta", "data"));
        response.setComplexityScore(7);
        response.setDependenciesAnalyzed(false);
        response.setOptimized(true);

        // Then
        assertThat(response.getPlanId()).isEqualTo("new-plan");
        assertThat(response.getStatus()).isEqualTo("failed");
        assertThat(response.getSteps()).hasSize(1);
        assertThat(response.getErrorMessage()).isEqualTo("Something went wrong");
        assertThat(response.getPlannerType()).isEqualTo("simple");
        assertThat(response.getMetadata()).containsKey("meta");
        assertThat(response.getComplexityScore()).isEqualTo(7);
        assertThat(response.isDependenciesAnalyzed()).isFalse();
        assertThat(response.isOptimized()).isTrue();
    }

    @Test
    @DisplayName("status constants should be correct")
    void statusConstants_shouldBeCorrect() {
        // Then
        assertThat(PlanGenerationResponse.STATUS_SUCCESS).isEqualTo("success");
        assertThat(PlanGenerationResponse.STATUS_FAILED).isEqualTo("failed");
        assertThat(PlanGenerationResponse.STATUS_FALLBACK).isEqualTo("fallback");
    }

    @Test
    @DisplayName("planner type constants should be correct")
    void plannerTypeConstants_shouldBeCorrect() {
        // Then
        assertThat(PlanGenerationResponse.PLANNER_LLM).isEqualTo("llm");
        assertThat(PlanGenerationResponse.PLANNER_SIMPLE).isEqualTo("simple");
        assertThat(PlanGenerationResponse.PLANNER_HYBRID).isEqualTo("hybrid");
    }

    @Test
    @DisplayName("builder should work with null steps")
    void builder_shouldWork_withNullSteps() {
        // When
        PlanGenerationResponse response = PlanGenerationResponse.builder()
                .planId("plan-1")
                .status("success")
                .steps(null)
                .build();

        // Then
        assertThat(response.getSteps()).isNull();
    }

    @Test
    @DisplayName("builder should work with null metadata")
    void builder_shouldWork_withNullMetadata() {
        // When
        PlanGenerationResponse response = PlanGenerationResponse.builder()
                .planId("plan-1")
                .status("success")
                .metadata(null)
                .build();

        // Then
        assertThat(response.getMetadata()).isNull();
    }
}
