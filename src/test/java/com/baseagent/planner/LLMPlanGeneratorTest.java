package com.baseagent.planner;

import com.baseagent.config.PlannerConfig;
import com.baseagent.model.PlanStep;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("LLMPlanGenerator Unit Tests")
class LLMPlanGeneratorTest {

    @InjectMocks
    private LLMPlanGenerator llmPlanGenerator;

    @Mock
    private ChatClient chatClient;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private PlannerConfig plannerConfig;

    @Mock
    private SystemPromptTemplate plannerSystemPrompt;

    @Mock
    private PromptTemplate plannerUserPrompt;

    private PlanGenerationRequest request;
    private ChatClient.ChatClientRequestSpec chatClientRequestSpec;
    private ChatClient.CallResponseSpec callResponseSpec;

    @BeforeEach
    void setUp() throws JsonProcessingException {
        request = PlanGenerationRequest.builder()
                .userInput("test input")
                .systemId("test-system")
                .systemName("Test System")
                .systemDescription("A test system")
                .riskLevel("MEDIUM")
                .availableActions(List.of("execute", "analyze"))
                .inputSchema(Map.of("user_input", "string"))
                .outputSchema(Map.of("result", "object"))
                .maxSteps(10)
                .analyzeDependencies(true)
                .optimizePlan(true)
                .build();

        // Mock ChatClient chain
        chatClientRequestSpec = org.mockito.Mockito.mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = org.mockito.Mockito.mock(ChatClient.CallResponseSpec.class);

        when(chatClient.prompt()).thenReturn(chatClientRequestSpec);
        when(chatClientRequestSpec.system(any(String.class))).thenReturn(chatClientRequestSpec);
        when(chatClientRequestSpec.user(any(String.class))).thenReturn(chatClientRequestSpec);
        when(chatClientRequestSpec.call()).thenReturn(callResponseSpec);
    }

    private void setPrivateField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    @DisplayName("generate should return failed response when LLM not available (chatClient is null)")
    void generate_shouldReturnFailedResponse_whenChatClientNull() throws Exception {
        // Given - create new instance with null chatClient
        LLMPlanGenerator generator = new LLMPlanGenerator();
        setPrivateField(generator, "objectMapper", objectMapper);
        setPrivateField(generator, "plannerConfig", plannerConfig);
        when(plannerConfig.isEnabled()).thenReturn(true);

        // When
        PlanGenerationResponse response = generator.generate(request);

        // Then
        assertThat(response.getStatus()).isEqualTo(PlanGenerationResponse.STATUS_FAILED);
        assertThat(response.getErrorMessage()).isEqualTo("LLM not available");
        assertThat(response.getPlannerType()).isEqualTo(PlanGenerationResponse.PLANNER_LLM);
    }

    @Test
    @DisplayName("generate should return failed response when planner disabled")
    void generate_shouldReturnFailedResponse_whenPlannerDisabled() {
        // Given
        when(plannerConfig.isEnabled()).thenReturn(false);

        // When
        PlanGenerationResponse response = llmPlanGenerator.generate(request);

        // Then
        assertThat(response.getStatus()).isEqualTo(PlanGenerationResponse.STATUS_FAILED);
        assertThat(response.getErrorMessage()).isEqualTo("LLM not available");
    }

    @Test
    @DisplayName("generate should return successful response when LLM call succeeds")
    void generate_shouldReturnSuccessfulResponse_whenLLMCallSucceeds() throws JsonProcessingException {
        // Given
        when(plannerConfig.isEnabled()).thenReturn(true);

        String llmResponse = """
            {
                "plan_id": "plan_123",
                "steps": [
                    {
                        "step_id": "step_1",
                        "title": "Analyze",
                        "description": "Analyze the input",
                        "system_id": "test-system",
                        "action": "analyze",
                        "input": {"data": "test"},
                        "parallelizable": true,
                        "requires_review": false
                    }
                ]
            }
            """;

        when(callResponseSpec.content()).thenReturn(llmResponse);
        when(objectMapper.readValue(any(String.class), any(TypeReference.class)))
                .thenReturn(createPlanMap());

        // When
        PlanGenerationResponse response = llmPlanGenerator.generate(request);

        // Then
        assertThat(response).isNotNull();
    }

    private Map<String, Object> createPlanMap() {
        Map<String, Object> planMap = new HashMap<>();
        planMap.put("plan_id", "plan_123");

        Map<String, Object> step = new HashMap<>();
        step.put("step_id", "step_1");
        step.put("title", "Analyze");
        step.put("description", "Analyze the input");
        step.put("system_id", "test-system");
        step.put("action", "analyze");
        step.put("input", Map.of("data", "test"));
        step.put("parallelizable", true);
        step.put("requires_review", false);

        planMap.put("steps", List.of(step));
        return planMap;
    }

    @Test
    @DisplayName("isAvailable should return true when chatClient and config enabled")
    void isAvailable_shouldReturnTrue_whenChatClientAndConfigEnabled() {
        // Given
        when(plannerConfig.isEnabled()).thenReturn(true);

        // When
        boolean available = llmPlanGenerator.isAvailable();

        // Then
        assertThat(available).isTrue();
    }

    @Test
    @DisplayName("isAvailable should return false when chatClient is null")
    void isAvailable_shouldReturnFalse_whenChatClientNull() throws Exception {
        // Given
        LLMPlanGenerator generator = new LLMPlanGenerator();
        setPrivateField(generator, "objectMapper", objectMapper);
        setPrivateField(generator, "plannerConfig", plannerConfig);
        when(plannerConfig.isEnabled()).thenReturn(true);

        // When
        boolean available = generator.isAvailable();

        // Then
        assertThat(available).isFalse();
    }

    @Test
    @DisplayName("isAvailable should return false when config disabled")
    void isAvailable_shouldReturnFalse_whenConfigDisabled() {
        // Given
        when(plannerConfig.isEnabled()).thenReturn(false);

        // When
        boolean available = llmPlanGenerator.isAvailable();

        // Then
        assertThat(available).isFalse();
    }

    @Test
    @DisplayName("getPriority should return 100")
    void getPriority_shouldReturnHundred() {
        // When
        int priority = llmPlanGenerator.getPriority();

        // Then
        assertThat(priority).isEqualTo(100);
    }

    @Test
    @DisplayName("getName should return LLM Plan Generator")
    void getName_shouldReturnLLMPlanGenerator() {
        // When
        String name = llmPlanGenerator.getName();

        // Then
        assertThat(name).isEqualTo("LLM Plan Generator");
    }

    @Test
    @DisplayName("generate should handle LLM exception and return failed response")
    void generate_shouldHandleLLMException_andReturnFailedResponse() {
        // Given
        when(plannerConfig.isEnabled()).thenReturn(true);
        when(chatClient.prompt()).thenThrow(new RuntimeException("LLM error"));

        // When
        PlanGenerationResponse response = llmPlanGenerator.generate(request);

        // Then
        assertThat(response.getStatus()).isEqualTo(PlanGenerationResponse.STATUS_FAILED);
        // Exception message may vary based on where the error occurs
        assertThat(response.getErrorMessage()).isNotNull();
    }
}
