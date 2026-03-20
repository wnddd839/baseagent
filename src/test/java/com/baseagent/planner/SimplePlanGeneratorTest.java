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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("SimplePlanGenerator Unit Tests")
class SimplePlanGeneratorTest {

    @InjectMocks
    private SimplePlanGenerator simplePlanGenerator;

    private PlanGenerationRequest request;

    @BeforeEach
    void setUp() {
        request = PlanGenerationRequest.builder()
                .userInput("test input")
                .systemId("test-system")
                .systemName("Test System")
                .systemDescription("A test system")
                .riskLevel("MEDIUM")
                .build();
    }

    @Test
    @DisplayName("generate should return success response with single step")
    void generate_shouldReturnSuccessResponse_withSingleStep() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(PlanGenerationResponse.STATUS_SUCCESS);
        assertThat(response.getPlanId()).startsWith("plan_");
        assertThat(response.getSteps()).hasSize(1);
        assertThat(response.getPlannerType()).isEqualTo(PlanGenerationResponse.PLANNER_SIMPLE);
    }

    @Test
    @DisplayName("generate should create step with correct system info")
    void generate_shouldCreateStep_withCorrectSystemInfo() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        PlanStep step = response.getSteps().get(0);
        assertThat(step.getSystemId()).isEqualTo("test-system");
        assertThat(step.getAction()).isEqualTo("execute");
        assertThat(step.getStepIndex()).isEqualTo(0);
        assertThat(step.getStatus()).isEqualTo(PlanStep.STATUS_PENDING);
    }

    @Test
    @DisplayName("generate should include user input in step")
    void generate_shouldIncludeUserInput_inStep() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        PlanStep step = response.getSteps().get(0);
        assertThat(step.getInput()).containsKey("user_input");
        assertThat(step.getInput().get("user_input")).isEqualTo("test input");
    }

    @Test
    @DisplayName("generate should set requiresReview true for HIGH risk level")
    void generate_shouldSetRequiresReview_trueForHighRiskLevel() {
        // Given
        request.setRiskLevel("HIGH");

        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.getSteps().get(0).isRequiresReview()).isTrue();
    }

    @Test
    @DisplayName("generate should set requiresReview false for MEDIUM risk level")
    void generate_shouldSetRequiresReview_falseForMediumRiskLevel() {
        // Given
        request.setRiskLevel("MEDIUM");

        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.getSteps().get(0).isRequiresReview()).isFalse();
    }

    @Test
    @DisplayName("generate should set requiresReview false for LOW risk level")
    void generate_shouldSetRequiresReview_falseForLowRiskLevel() {
        // Given
        request.setRiskLevel("LOW");

        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.getSteps().get(0).isRequiresReview()).isFalse();
    }

    @Test
    @DisplayName("generate should set default timeout and retries")
    void generate_shouldSetDefaultTimeoutAndRetries() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        PlanStep step = response.getSteps().get(0);
        assertThat(step.getMaxRetries()).isEqualTo(2);
        assertThat(step.getTimeoutSeconds()).isEqualTo(60);
    }

    @Test
    @DisplayName("generate should return complexity score of 1")
    void generate_shouldReturnComplexityScore_ofOne() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.getComplexityScore()).isEqualTo(1);
    }

    @Test
    @DisplayName("generate should mark as not optimized")
    void generate_shouldMarkAsNotOptimized() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.isOptimized()).isFalse();
        assertThat(response.isDependenciesAnalyzed()).isFalse();
    }

    @Test
    @DisplayName("isAvailable should always return true")
    void isAvailable_shouldAlwaysReturnTrue() {
        // When
        boolean available = simplePlanGenerator.isAvailable();

        // Then
        assertThat(available).isTrue();
    }

    @Test
    @DisplayName("getPriority should return 10")
    void getPriority_shouldReturnTen() {
        // When
        int priority = simplePlanGenerator.getPriority();

        // Then
        assertThat(priority).isEqualTo(10);
    }

    @Test
    @DisplayName("getName should return Simple Plan Generator")
    void getName_shouldReturnSimplePlanGenerator() {
        // When
        String name = simplePlanGenerator.getName();

        // Then
        assertThat(name).isEqualTo("Simple Plan Generator");
    }

    @Test
    @DisplayName("generate should include metadata with generator info")
    void generate_shouldIncludeMetadata_withGeneratorInfo() {
        // When
        PlanGenerationResponse response = simplePlanGenerator.generate(request);

        // Then
        assertThat(response.getMetadata()).isNotNull();
        assertThat(response.getMetadata().get("generator")).isEqualTo("SimplePlanGenerator");
        assertThat(response.getMetadata().get("description")).isEqualTo("Single-step fallback plan");
    }
}
