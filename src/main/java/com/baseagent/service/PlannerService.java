package com.baseagent.service;

import com.baseagent.model.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baseagent.config.PlannerConfig;

import java.util.*;

@Service
@Slf4j
public class PlannerService {

    @Autowired(required = false)
    private ChatClient chatClient;

    @Autowired
    private SystemRegistryService systemRegistry;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlannerConfig plannerConfig;

    @Autowired
    private SystemPromptTemplate plannerSystemPrompt;

    @Autowired
    private PromptTemplate plannerUserPrompt;

    public ExecutionPlan plan(String userInput, String selectedSystemId) {
        SystemManifest system = systemRegistry.getSystem(selectedSystemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found: " + selectedSystemId));

        // Try LLM planning first
        if (chatClient != null) {
            try {
                return llmPlan(userInput, system);
            } catch (Exception e) {
                log.warn("LLM planning failed, falling back to simple plan: {}", e.getMessage());
            }
        }

        // Fallback to simple plan
        return simplePlan(userInput, system);
    }

    private ExecutionPlan llmPlan(String userInput, SystemManifest system) {
        // Check if LLM is available
        if (!isLlmAvailable()) {
            log.debug("LLM not available, using simple plan");
            return simplePlan(userInput, system);
        }

        // Build system prompt using template
        Map<String, Object> systemVars = new HashMap<>();
        systemVars.put("systemName", system.getName());
        systemVars.put("systemDescription", system.getDescription());
        systemVars.put("systemId", system.getId());
        systemVars.put("riskLevel", system.getRiskLevel());
        systemVars.put("availableActions", "execute, analyze, validate");
        systemVars.put("inputSchema", system.getInputSchema() != null ?
            objectMapper.valueToTree(system.getInputSchema()).toString() : "{\"user_input\": \"string\"}");
        systemVars.put("outputSchema", system.getOutputSchema() != null ?
            objectMapper.valueToTree(system.getOutputSchema()).toString() : "{\"plan_id\": \"string\", \"steps\": [...]}");
        systemVars.put("maxSteps", plannerConfig.getMaxSteps());

        org.springframework.ai.chat.prompt.Prompt systemPrompt = plannerSystemPrompt.create(systemVars);

        // Build user prompt using template
        Map<String, Object> userVars = new HashMap<>();
        userVars.put("userRequest", userInput);
        userVars.put("context", "");

        org.springframework.ai.chat.prompt.Prompt userPrompt = plannerUserPrompt.create(userVars);

        // Call LLM with prompts using Spring AI 1.0.0-M6 API
        String response = chatClient.prompt()
                .system(systemPrompt.getContents())
                .user(userPrompt.getContents())
                .call()
                .content();
        log.debug("LLM response: {}", response);

        return parsePlanResponse(response, userInput, system);
    }

    private boolean isLlmAvailable() {
        if (chatClient == null) {
            log.debug("ChatClient is not available");
            return false;
        }
        if (!plannerConfig.isEnabled()) {
            log.debug("Planner LLM is disabled");
            return false;
        }
        // Let ChatClient handle API key validation automatically
        // Spring AI will throw an exception if the API key is missing
        return true;
    }

    private ExecutionPlan parsePlanResponse(String jsonResponse, String userInput, SystemManifest system) {
        try {
            // Try to extract JSON from response
            String json = extractJson(jsonResponse);
            Map<String, Object> planMap = objectMapper.readValue(json, Map.class);

            String planId = safeGetString(planMap, "plan_id", "plan_" + UUID.randomUUID().toString().substring(0, 8));

            List<PlanStep> steps = new ArrayList<>();
            Object stepsObj = planMap.get("steps");
            // 【修复类型转换】安全类型转换，避免 ClassCastException
            if (stepsObj instanceof List<?> stepsList) {
                for (int i = 0; i < stepsList.size(); i++) {
                    Object stepObj = stepsList.get(i);
                    if (!(stepObj instanceof Map)) continue;
                    @SuppressWarnings("unchecked")
                    Map<String, Object> stepData = (Map<String, Object>) stepObj;
                    PlanStep step = PlanStep.builder()
                            .stepId(safeGetString(stepData, "step_id", "step_" + (i + 1)))
                            .systemId(safeGetString(stepData, "system_id", system.getId()))
                            .action(safeGetString(stepData, "action", "execute"))
                            .input(safeGetMap(stepData, "input"))
                            .status(PlanStep.STATUS_PENDING)
                            .build();
                    steps.add(step);
                }
            }

            return ExecutionPlan.builder()
                    .planId(planId)
                    .planJson(objectMapper.writeValueAsString(steps))
                    .status(ExecutionPlan.STATUS_PENDING)
                    .build();

        } catch (JsonProcessingException e) {
            log.error("Failed to parse LLM response: {}", e.getMessage());
            return simplePlan(userInput, system);
        }
    }

    /**
     * 安全获取字符串值
     */
    private String safeGetString(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value instanceof String str ? str : defaultValue;
    }

    /**
     * 安全获取 Map 值
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> safeGetMap(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private String extractJson(String response) {
        // Extract JSON from markdown code block or plain text
        int start = response.indexOf("{");
        int end = response.lastIndexOf("}");
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }
        return response;
    }

    private ExecutionPlan simplePlan(String userInput, SystemManifest system) {
        String planId = "plan_" + UUID.randomUUID().toString().substring(0, 8);

        // Simple single-step plan
        PlanStep step = PlanStep.builder()
                .stepId("step_1")
                .systemId(system.getId())
                .action("execute")
                .input(Map.of("user_input", userInput))
                .status(PlanStep.STATUS_PENDING)
                .build();

        List<PlanStep> steps = List.of(step);

        try {
            return ExecutionPlan.builder()
                    .planId(planId)
                    .planJson(objectMapper.writeValueAsString(steps))
                    .status(ExecutionPlan.STATUS_PENDING)
                    .build();
        } catch (JsonProcessingException e) {
            // 【修复异常类型】使用自定义异常代替 RuntimeException
            throw new com.baseagent.exception.ExecutionException(
                    "Failed to serialize plan: " + e.getMessage(),
                    "Plan serialization failed");
        }
    }

    public List<PlanStep> parseSteps(String planJson) {
        try {
            return objectMapper.readValue(planJson,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, PlanStep.class));
        } catch (JsonProcessingException e) {
            log.error("Failed to parse plan steps: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
}
