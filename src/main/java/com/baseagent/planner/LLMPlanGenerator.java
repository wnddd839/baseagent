package com.baseagent.planner;

import com.baseagent.config.PlannerConfig;
import com.baseagent.model.PlanStep;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * LLM-based plan generator implementation
 */
@Component
@Slf4j
public class LLMPlanGenerator implements PlanGenerator {

    private static final int PRIORITY = 100;

    @Autowired(required = false)
    private ChatClient chatClient;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlannerConfig plannerConfig;

    @Autowired
    private SystemPromptTemplate plannerSystemPrompt;

    @Autowired
    private PromptTemplate plannerUserPrompt;

    @Override
    public PlanGenerationResponse generate(PlanGenerationRequest request) {
        if (!isAvailable()) {
            return PlanGenerationResponse.builder()
                    .status(PlanGenerationResponse.STATUS_FAILED)
                    .errorMessage("LLM not available")
                    .plannerType(PlanGenerationResponse.PLANNER_LLM)
                    .build();
        }

        try {
            // Build prompts
            var systemPrompt = buildSystemPrompt(request);
            var userPrompt = buildUserPrompt(request);

            // Call LLM
            String response = chatClient.prompt()
                    .system(systemPrompt)
                    .user(userPrompt)
                    .call()
                    .content();

            log.debug("LLM plan response: {}", response);

            // Parse response
            return parseLLMResponse(response, request);

        } catch (Exception e) {
            log.error("LLM plan generation failed: {}", e.getMessage(), e);
            return PlanGenerationResponse.builder()
                    .status(PlanGenerationResponse.STATUS_FAILED)
                    .errorMessage(e.getMessage())
                    .plannerType(PlanGenerationResponse.PLANNER_LLM)
                    .build();
        }
    }

    @Override
    public boolean isAvailable() {
        return chatClient != null && plannerConfig.isEnabled();
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    @Override
    public String getName() {
        return "LLM Plan Generator";
    }

    private String buildSystemPrompt(PlanGenerationRequest request) {
        Map<String, Object> systemVars = new HashMap<>();
        systemVars.put("systemName", request.getSystemName());
        systemVars.put("systemDescription", request.getSystemDescription());
        systemVars.put("systemId", request.getSystemId());
        systemVars.put("riskLevel", request.getRiskLevel());
        systemVars.put("availableActions", request.getAvailableActions() != null ?
                String.join(", ", request.getAvailableActions()) : "execute, analyze, validate");
        systemVars.put("inputSchema", request.getInputSchema() != null ?
                toJson(request.getInputSchema()) : "{\"user_input\": \"string\"}");
        systemVars.put("outputSchema", request.getOutputSchema() != null ?
                toJson(request.getOutputSchema()) : "{\"result\": \"object\"}");
        systemVars.put("maxSteps", request.getMaxSteps());

        return plannerSystemPrompt.create(systemVars).getContents();
    }

    private String buildUserPrompt(PlanGenerationRequest request) {
        Map<String, Object> userVars = new HashMap<>();
        userVars.put("userRequest", request.getUserInput());

        String contextStr = "";
        if (request.getContext() != null && !request.getContext().isEmpty()) {
            contextStr = toJson(request.getContext());
        }
        if (request.getExecutionHistory() != null && !request.getExecutionHistory().isEmpty()) {
            contextStr += "\n\nExecution history:\n" + toJson(request.getExecutionHistory());
        }
        userVars.put("context", contextStr);

        return plannerUserPrompt.create(userVars).getContents();
    }

    private PlanGenerationResponse parseLLMResponse(String response, PlanGenerationRequest request) {
        try {
            String json = extractJson(response);
            Map<String, Object> planMap = objectMapper.readValue(json, new TypeReference<>() {});

            String planId = (String) planMap.getOrDefault("plan_id",
                    "plan_" + UUID.randomUUID().toString().substring(0, 8));

            List<PlanStep> steps = new ArrayList<>();
            List<Map<String, Object>> stepsData = (List<Map<String, Object>>) planMap.get("steps");

            int complexityScore = estimateComplexity(stepsData);

            if (stepsData != null) {
                for (int i = 0; i < stepsData.size(); i++) {
                    Map<String, Object> stepData = stepsData.get(i);
                    if (stepData == null) continue;

                    PlanStep step = PlanStep.builder()
                            .stepId((String) stepData.getOrDefault("step_id", "step_" + (i + 1)))
                            .title((String) stepData.getOrDefault("title", "Step " + (i + 1)))
                            .description((String) stepData.getOrDefault("description", ""))
                            .systemId((String) stepData.getOrDefault("system_id", request.getSystemId()))
                            .action((String) stepData.get("action"))
                            .input((Map<String, Object>) stepData.get("input"))
                            .status(PlanStep.STATUS_PENDING)
                            .stepIndex(i)
                            .dependsOn((List<String>) stepData.get("depends_on"))
                            .parallelizable(Boolean.TRUE.equals(stepData.get("parallelizable")))
                            .requiresReview(Boolean.TRUE.equals(stepData.get("requires_review")))
                            .build();
                    steps.add(step);
                }
            }

            return PlanGenerationResponse.builder()
                    .planId(planId)
                    .status(PlanGenerationResponse.STATUS_SUCCESS)
                    .steps(steps)
                    .plannerType(PlanGenerationResponse.PLANNER_LLM)
                    .complexityScore(complexityScore)
                    .dependenciesAnalyzed(request.isAnalyzeDependencies())
                    .optimized(request.isOptimizePlan())
                    .metadata(Map.of(
                            "rawResponse", response,
                            "stepCount", steps.size()
                    ))
                    .build();

        } catch (JsonProcessingException e) {
            log.error("Failed to parse LLM response: {}", e.getMessage());
            return PlanGenerationResponse.builder()
                    .status(PlanGenerationResponse.STATUS_FAILED)
                    .errorMessage("Failed to parse LLM response: " + e.getMessage())
                    .plannerType(PlanGenerationResponse.PLANNER_LLM)
                    .build();
        }
    }

    private int estimateComplexity(List<Map<String, Object>> stepsData) {
        if (stepsData == null || stepsData.isEmpty()) {
            return 1;
        }

        int score = 1;
        score += stepsData.size() / 3;  // More steps = more complex

        // Check for dependencies
        for (Map<String, Object> step : stepsData) {
            if (step.get("depends_on") != null) {
                score += 1;
            }
            if (Boolean.TRUE.equals(step.get("parallelizable"))) {
                score -= 0.5;
            }
            if (Boolean.TRUE.equals(step.get("requires_review"))) {
                score += 1;
            }
        }

        return Math.max(1, Math.min(10, score));
    }

    private String extractJson(String response) {
        // Try to find JSON in markdown code block
        int codeBlockStart = response.indexOf("```json");
        if (codeBlockStart >= 0) {
            codeBlockStart += 7;
            int codeBlockEnd = response.indexOf("```", codeBlockStart);
            if (codeBlockEnd > codeBlockStart) {
                return response.substring(codeBlockStart, codeBlockEnd).trim();
            }
        }

        // Try to find JSON in regular code block
        int codeStart = response.indexOf("```");
        if (codeStart >= 0) {
            codeStart += 3;
            int codeEnd = response.indexOf("```", codeStart);
            if (codeEnd > codeStart) {
                return response.substring(codeStart, codeEnd).trim();
            }
        }

        // Try to find JSON directly
        int start = response.indexOf("{");
        int end = response.lastIndexOf("}");
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }

        // Try array
        start = response.indexOf("[");
        end = response.lastIndexOf("]");
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }

        return response;
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize to JSON: {}", e.getMessage());
            return "{}";
        }
    }
}
