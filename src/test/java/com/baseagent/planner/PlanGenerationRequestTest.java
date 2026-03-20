package com.baseagent.planner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PlanGenerationRequest Unit Tests")
class PlanGenerationRequestTest {

    @Test
    @DisplayName("builder should create instance with all fields")
    void builder_shouldCreateInstance_withAllFields() {
        // Given
        Map<String, Object> context = Map.of("key", "value");
        Map<String, Object> inputSchema = Map.of("user_input", "string");
        List<String> actions = List.of("execute", "analyze");
        List<Map<String, Object>> history = List.of(Map.of("step", "1"));

        // When
        PlanGenerationRequest request = PlanGenerationRequest.builder()
                .userInput("test input")
                .systemId("test-system")
                .systemName("Test System")
                .systemDescription("A test system")
                .riskLevel("MEDIUM")
                .availableActions(actions)
                .inputSchema(inputSchema)
                .outputSchema(Map.of("result", "object"))
                .context(context)
                .maxSteps(5)
                .analyzeDependencies(true)
                .optimizePlan(false)
                .executionHistory(history)
                .parentPlanId("parent-123")
                .build();

        // Then
        assertThat(request.getUserInput()).isEqualTo("test input");
        assertThat(request.getSystemId()).isEqualTo("test-system");
        assertThat(request.getSystemName()).isEqualTo("Test System");
        assertThat(request.getSystemDescription()).isEqualTo("A test system");
        assertThat(request.getRiskLevel()).isEqualTo("MEDIUM");
        assertThat(request.getAvailableActions()).isEqualTo(actions);
        assertThat(request.getInputSchema()).isEqualTo(inputSchema);
        assertThat(request.getOutputSchema()).isEqualTo(Map.of("result", "object"));
        assertThat(request.getContext()).isEqualTo(context);
        assertThat(request.getMaxSteps()).isEqualTo(5);
        assertThat(request.isAnalyzeDependencies()).isTrue();
        assertThat(request.isOptimizePlan()).isFalse();
        assertThat(request.getExecutionHistory()).isEqualTo(history);
        assertThat(request.getParentPlanId()).isEqualTo("parent-123");
    }

    @Test
    @DisplayName("default values should be applied")
    void defaultValues_shouldBeApplied() {
        // When
        PlanGenerationRequest request = PlanGenerationRequest.builder()
                .userInput("test")
                .systemId("system")
                .build();

        // Then
        assertThat(request.getMaxSteps()).isEqualTo(10);
        assertThat(request.isAnalyzeDependencies()).isTrue();
        assertThat(request.isOptimizePlan()).isTrue();
    }

    @Test
    @DisplayName("no args constructor should create instance")
    void noArgsConstructor_shouldCreateInstance() {
        // When
        PlanGenerationRequest request = new PlanGenerationRequest();

        // Then
        assertThat(request).isNotNull();
    }

    @Test
    @DisplayName("all args constructor should create instance")
    void allArgsConstructor_shouldCreateInstance() {
        // Given
        List<String> actions = List.of("execute");

        // When
        PlanGenerationRequest request = new PlanGenerationRequest(
                "input", "systemId", "systemName", "desc",
                "HIGH", actions, Map.of(), Map.of(),
                Map.of(), 5, true, false, List.of(), "parent"
        );

        // Then
        assertThat(request.getUserInput()).isEqualTo("input");
        assertThat(request.getSystemId()).isEqualTo("systemId");
        assertThat(request.getRiskLevel()).isEqualTo("HIGH");
        assertThat(request.getMaxSteps()).isEqualTo(5);
        assertThat(request.isAnalyzeDependencies()).isTrue();
        assertThat(request.isOptimizePlan()).isFalse();
    }

    @Test
    @DisplayName("setters and getters should work correctly")
    void settersAndGetters_shouldWorkCorrectly() {
        // Given
        PlanGenerationRequest request = new PlanGenerationRequest();

        // When
        request.setUserInput("new input");
        request.setSystemId("new-system");
        request.setSystemName("New System");
        request.setSystemDescription("New description");
        request.setRiskLevel("LOW");
        request.setAvailableActions(List.of("test"));
        request.setInputSchema(Map.of("test", "schema"));
        request.setOutputSchema(Map.of("test", "output"));
        request.setContext(Map.of("ctx", "data"));
        request.setMaxSteps(20);
        request.setAnalyzeDependencies(false);
        request.setOptimizePlan(false);
        request.setExecutionHistory(List.of());
        request.setParentPlanId("parent-1");

        // Then
        assertThat(request.getUserInput()).isEqualTo("new input");
        assertThat(request.getSystemId()).isEqualTo("new-system");
        assertThat(request.getSystemName()).isEqualTo("New System");
        assertThat(request.getSystemDescription()).isEqualTo("New description");
        assertThat(request.getRiskLevel()).isEqualTo("LOW");
        assertThat(request.getAvailableActions()).containsExactly("test");
        assertThat(request.getInputSchema()).containsKey("test");
        assertThat(request.getOutputSchema()).containsKey("test");
        assertThat(request.getContext()).containsKey("ctx");
        assertThat(request.getMaxSteps()).isEqualTo(20);
        assertThat(request.isAnalyzeDependencies()).isFalse();
        assertThat(request.isOptimizePlan()).isFalse();
        assertThat(request.getExecutionHistory()).isEmpty();
        assertThat(request.getParentPlanId()).isEqualTo("parent-1");
    }
}
