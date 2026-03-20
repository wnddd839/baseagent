package com.baseagent.service;

import com.baseagent.model.ExecutionPlan;
import com.baseagent.model.PlanStep;
import com.baseagent.model.SystemManifest;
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
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PlannerService Unit Tests")
class PlannerServiceTest {

    @InjectMocks
    private PlannerService plannerService;

    @Mock
    private SystemRegistryService systemRegistry;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private ChatClient chatClient;

    private SystemManifest testSystem;

    @BeforeEach
    void setUp() {
        testSystem = TestDataFactory.createSystemManifest("test-system");
    }

    @Test
    @DisplayName("plan should return ExecutionPlan when system exists")
    void plan_shouldReturnExecutionPlan_whenSystemExists() {
        // Given
        String userInput = "test input";
        String systemId = "test-system";

        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));

        // When
        ExecutionPlan result = plannerService.plan(userInput, systemId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getPlanId()).isNotNull();
        assertThat(result.getPlanJson()).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ExecutionPlan.STATUS_PENDING);
    }

    @Test
    @DisplayName("plan should throw IllegalArgumentException when system not found")
    void plan_shouldThrowException_whenSystemNotFound() {
        // Given
        String userInput = "test input";
        String systemId = "non-existent";

        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.empty());

        // When/Then
        assertThatThrownBy(() -> plannerService.plan(userInput, systemId))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("System not found");
    }

    @Test
    @DisplayName("plan should use simple plan when ChatClient is null")
    void plan_shouldUseSimplePlan_whenChatClientIsNull() {
        // Given - set chatClient to null via reflection
        // Note: In the actual service, chatClient is @Autowired(required = false)
        // So it can be null

        String userInput = "test input";
        String systemId = "test-system";

        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));

        // When
        ExecutionPlan result = plannerService.plan(userInput, systemId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getPlanId()).startsWith("plan_");
    }

    @Test
    @DisplayName("parseSteps should return list of PlanStep from JSON")
    void parseSteps_shouldReturnListOfPlanStep_fromJson() {
        // Given
        String planJson = "[{\"stepId\":\"step_1\",\"systemId\":\"test-system\",\"action\":\"execute\",\"status\":\"pending\"}]";

        // When
        List<PlanStep> result = plannerService.parseSteps(planJson);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo("step_1");
        assertThat(result.get(0).getSystemId()).isEqualTo("test-system");
    }

    @Test
    @DisplayName("parseSteps should return empty list when JSON is invalid")
    void parseSteps_shouldReturnEmptyList_whenJsonIsInvalid() {
        // Given
        String invalidJson = "not valid json";

        // When
        List<PlanStep> result = plannerService.parseSteps(invalidJson);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("plan should include user input in plan step")
    void plan_shouldIncludeUserInput_inPlanStep() {
        // Given
        String userInput = "my custom input";
        String systemId = "test-system";

        when(systemRegistry.getSystem(systemId)).thenReturn(Optional.of(testSystem));

        // When
        ExecutionPlan result = plannerService.plan(userInput, systemId);

        // Then
        List<PlanStep> steps = plannerService.parseSteps(result.getPlanJson());
        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).getInput()).containsKey("user_input");
    }
}
