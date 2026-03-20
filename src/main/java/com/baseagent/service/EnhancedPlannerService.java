package com.baseagent.service;

import com.baseagent.model.*;
import com.baseagent.config.PlannerConfig;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class EnhancedPlannerService {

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

    @Autowired
    private PolicyService policyService;

    public ExecutionPlan plan(String userInput, String selectedSystemId) {
        SystemManifest system = systemRegistry.getSystem(selectedSystemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found: " + selectedSystemId));

        // Try LLM planning first
        if (chatClient != null && isLlmAvailable()) {
            try {
                return llmPlan(userInput, system);
            } catch (Exception e) {
                log.warn("LLM planning failed, falling back to enhanced simple plan: {}", e.getMessage());
            }
        }

        // Fallback to enhanced simple plan
        return enhancedSimplePlan(userInput, system);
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
        return true;
    }

    private ExecutionPlan llmPlan(String userInput, SystemManifest system) {
        // Build enhanced system prompt
        Map<String, Object> systemVars = new HashMap<>();
        systemVars.put("systemName", system.getName());
        systemVars.put("systemDescription", system.getDescription());
        systemVars.put("systemId", system.getId());
        systemVars.put("riskLevel", system.getRiskLevel());
        systemVars.put("outputReviewRequired", system.isOutputReviewRequired());
        systemVars.put("availableActions", getAvailableActions(system));
        systemVars.put("inputSchema", system.getInputSchema() != null ?
            objectMapper.valueToTree(system.getInputSchema()).toString() : "{\"user_input\": \"string\"}");
        systemVars.put("outputSchema", system.getOutputSchema() != null ?
            objectMapper.valueToTree(system.getOutputSchema()).toString() : "{}");
        systemVars.put("maxSteps", plannerConfig.getMaxSteps());
        systemVars.put("planningInstructions", getPlanningInstructions());

        org.springframework.ai.chat.prompt.Prompt systemPrompt = plannerSystemPrompt.create(systemVars);

        // Build user prompt
        Map<String, Object> userVars = new HashMap<>();
        userVars.put("userRequest", userInput);
        userVars.put("context", "");
        userVars.put("systemCapabilities", getSystemCapabilities(system));

        org.springframework.ai.chat.prompt.Prompt userPrompt = plannerUserPrompt.create(userVars);

        // Call LLM
        String response = chatClient.prompt()
                .system(systemPrompt.getContents())
                .user(userPrompt.getContents())
                .call()
                .content();
        
        log.debug("LLM planning response: {}", response);

        return parseEnhancedPlanResponse(response, userInput, system);
    }

    private String getAvailableActions(SystemManifest system) {
        List<String> actions = new ArrayList<>();
        actions.add("execute");
        
        if (system.getOutputSchema() != null) {
            actions.add("analyze");
            actions.add("validate");
        }
        
        if (system.isOutputReviewRequired()) {
            actions.add("review");
        }
        
        return String.join(", ", actions);
    }

    private String getPlanningInstructions() {
        return """
            Create a detailed execution plan with the following requirements:
            1. Break down the task into logical steps
            2. Specify dependencies between steps
            3. Mark steps that require review based on risk level
            4. Include error handling and retry logic
            5. Consider parallel execution where possible
            6. Provide clear input/output specifications for each step
            """;
    }

    private String getSystemCapabilities(SystemManifest system) {
        StringBuilder capabilities = new StringBuilder();
        capabilities.append("System: ").append(system.getName()).append("\n");
        capabilities.append("Description: ").append(system.getDescription()).append("\n");
        capabilities.append("Risk Level: ").append(system.getRiskLevel()).append("\n");
        capabilities.append("Output Review Required: ").append(system.isOutputReviewRequired()).append("\n");
        
        if (system.getInputSchema() != null) {
            capabilities.append("Input Schema: ").append(system.getInputSchema()).append("\n");
        }
        
        if (system.getOutputSchema() != null) {
            capabilities.append("Output Schema: ").append(system.getOutputSchema()).append("\n");
        }
        
        return capabilities.toString();
    }

    private ExecutionPlan parseEnhancedPlanResponse(String jsonResponse, String userInput, SystemManifest system) {
        try {
            String json = extractJson(jsonResponse);
            Map<String, Object> planMap = objectMapper.readValue(json, Map.class);

            String planId = (String) planMap.getOrDefault("plan_id", 
                "plan_" + UUID.randomUUID().toString().substring(0, 8));
            
            String goal = (String) planMap.getOrDefault("goal", userInput);
            String integrationMode = (String) planMap.getOrDefault("integration_mode", "single_system");

            List<PlanStep> steps = new ArrayList<>();
            List<Map<String, Object>> stepsData = (List<Map<String, Object>>) planMap.get("steps");
            
            if (stepsData != null) {
                for (int i = 0; i < stepsData.size(); i++) {
                    Map<String, Object> stepData = stepsData.get(i);
                    if (stepData == null) continue;
                    
                    PlanStep step = parseStepFromMap(stepData, i, system);
                    steps.add(step);
                }
            }

            // Validate and enhance steps
            steps = validateAndEnhanceSteps(steps, system);

            // Create execution plan
            ExecutionPlan plan = ExecutionPlan.builder()
                    .planId(planId)
                    .goal(goal)
                    .planJson(objectMapper.writeValueAsString(steps))
                    .status(ExecutionPlan.STATUS_PENDING)
                    .plannerName("llm_planner")
                    .plannerVersion("1.0")
                    .integrationMode(integrationMode)
                    .metadataJson(objectMapper.writeValueAsString(createPlanMetadata(planMap)))
                    .build();

            log.info("Created enhanced plan: {} with {} steps", planId, steps.size());
            return plan;

        } catch (JsonProcessingException e) {
            log.error("Failed to parse enhanced LLM response: {}", e.getMessage());
            return enhancedSimplePlan(userInput, system);
        }
    }

    private PlanStep parseStepFromMap(Map<String, Object> stepData, int index, SystemManifest system) {
        String stepId = (String) stepData.getOrDefault("step_id", "step_" + (index + 1));
        String title = (String) stepData.getOrDefault("title", "Step " + (index + 1));
        String description = (String) stepData.get("description");
        String systemId = (String) stepData.getOrDefault("system_id", system.getId());
        String action = (String) stepData.getOrDefault("action", "execute");
        
        @SuppressWarnings("unchecked")
        Map<String, Object> input = (Map<String, Object>) stepData.get("input");
        
        @SuppressWarnings("unchecked")
        List<String> dependsOn = (List<String>) stepData.get("depends_on");
        
        boolean requiresReview = Boolean.TRUE.equals(stepData.get("requires_review"));
        String reviewReason = (String) stepData.get("review_reason");
        
        int maxRetries = stepData.containsKey("max_retries") ? 
            ((Number) stepData.get("max_retries")).intValue() : 3;
        
        int timeoutSeconds = stepData.containsKey("timeout_seconds") ? 
            ((Number) stepData.get("timeout_seconds")).intValue() : 300;
        
        boolean parallelizable = Boolean.TRUE.equals(stepData.get("parallelizable"));

        return PlanStep.builder()
                .stepId(stepId)
                .title(title)
                .description(description)
                .systemId(systemId)
                .action(action)
                .input(input)
                .dependsOn(dependsOn)
                .stepIndex(index)
                .requiresReview(requiresReview)
                .reviewReason(reviewReason)
                .maxRetries(maxRetries)
                .timeoutSeconds(timeoutSeconds)
                .parallelizable(parallelizable)
                .status(PlanStep.STATUS_PENDING)
                .retryCount(0)
                .build();
    }

    private List<PlanStep> validateAndEnhanceSteps(List<PlanStep> steps, SystemManifest system) {
        // Validate dependencies
        Set<String> stepIds = steps.stream()
                .map(PlanStep::getStepId)
                .collect(Collectors.toSet());
        
        for (PlanStep step : steps) {
            if (step.getDependsOn() != null) {
                for (String dep : step.getDependsOn()) {
                    if (!stepIds.contains(dep)) {
                        log.warn("Step {} has invalid dependency: {}", step.getStepId(), dep);
                        step.setDependsOn(step.getDependsOn().stream()
                                .filter(d -> stepIds.contains(d))
                                .collect(Collectors.toList()));
                    }
                }
            }
            
            // Set review requirement based on system policy
            if (!step.isRequiresReview() && policyService.requiresOutputReview(system)) {
                step.setRequiresReview(true);
                step.setReviewReason("System policy requires review for this type of operation");
            }
            
            // Ensure systemId is set
            if (step.getSystemId() == null) {
                step.setSystemId(system.getId());
            }
        }
        
        return steps;
    }

    private Map<String, Object> createPlanMetadata(Map<String, Object> planMap) {
        Map<String, Object> metadata = new HashMap<>();
        
        if (planMap.containsKey("metadata")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> planMetadata = (Map<String, Object>) planMap.get("metadata");
            metadata.putAll(planMetadata);
        }
        
        metadata.put("created_at", new Date().toString());
        metadata.put("planner_type", "enhanced_llm");
        
        return metadata;
    }

    private ExecutionPlan enhancedSimplePlan(String userInput, SystemManifest system) {
        String planId = "plan_" + UUID.randomUUID().toString().substring(0, 8);
        
        // Create a simple but enhanced plan
        List<PlanStep> steps = new ArrayList<>();
        
        // Step 1: Input validation
        PlanStep validationStep = PlanStep.builder()
                .stepId("step_1")
                .title("Input Validation")
                .description("Validate and prepare input for execution")
                .systemId(system.getId())
                .action("validate")
                .input(Map.of("user_input", userInput))
                .stepIndex(0)
                .requiresReview(false)
                .maxRetries(1)
                .timeoutSeconds(30)
                .status(PlanStep.STATUS_PENDING)
                .build();
        steps.add(validationStep);
        
        // Step 2: Main execution
        PlanStep executionStep = PlanStep.builder()
                .stepId("step_2")
                .title("Main Execution")
                .description("Execute the main task")
                .systemId(system.getId())
                .action("execute")
                .input(Map.of("user_input", userInput))
                .dependsOn(List.of("step_1"))
                .stepIndex(1)
                .requiresReview(system.isOutputReviewRequired())
                .reviewReason(system.isOutputReviewRequired() ? 
                    "System requires output review" : null)
                .maxRetries(3)
                .timeoutSeconds(300)
                .status(PlanStep.STATUS_PENDING)
                .build();
        steps.add(executionStep);
        
        // Step 3: Result processing (if output schema exists)
        if (system.getOutputSchema() != null) {
            PlanStep processingStep = PlanStep.builder()
                    .stepId("step_3")
                    .title("Result Processing")
                    .description("Process and format the execution result")
                    .systemId(system.getId())
                    .action("process")
                    .input(Map.of("user_input", userInput))
                    .dependsOn(List.of("step_2"))
                    .stepIndex(2)
                    .requiresReview(false)
                    .maxRetries(2)
                    .timeoutSeconds(60)
                    .status(PlanStep.STATUS_PENDING)
                    .build();
            steps.add(processingStep);
        }

        try {
            Map<String, Object> metadata = Map.of(
                "created_at", new Date().toString(),
                "planner_type", "enhanced_simple",
                "step_count", steps.size()
            );
            
            ExecutionPlan plan = ExecutionPlan.builder()
                    .planId(planId)
                    .goal(userInput)
                    .planJson(objectMapper.writeValueAsString(steps))
                    .status(ExecutionPlan.STATUS_PENDING)
                    .plannerName("enhanced_simple_planner")
                    .plannerVersion("1.0")
                    .integrationMode("single_system")
                    .metadataJson(objectMapper.writeValueAsString(metadata))
                    .build();
            
            log.info("Created enhanced simple plan: {} with {} steps", planId, steps.size());
            return plan;
            
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize enhanced plan", e);
        }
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

    public List<PlanStep> parseSteps(String planJson) {
        try {
            return objectMapper.readValue(planJson,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, PlanStep.class));
        } catch (JsonProcessingException e) {
            log.error("Failed to parse plan steps: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    public ExecutionPlan validatePlan(ExecutionPlan plan) {
        List<PlanStep> steps = parseSteps(plan.getPlanJson());
        
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("Plan has no steps");
        }
        
        // Check for circular dependencies
        if (hasCircularDependencies(steps)) {
            throw new IllegalArgumentException("Plan has circular dependencies");
        }
        
        // Check for missing dependencies
        Set<String> stepIds = steps.stream()
                .map(PlanStep::getStepId)
                .collect(Collectors.toSet());
        
        for (PlanStep step : steps) {
            if (step.getDependsOn() != null) {
                for (String dep : step.getDependsOn()) {
                    if (!stepIds.contains(dep)) {
                        throw new IllegalArgumentException(
                            String.format("Step %s has missing dependency: %s", step.getStepId(), dep));
                    }
                }
            }
        }
        
        return plan;
    }

    private boolean hasCircularDependencies(List<PlanStep> steps) {
        Map<String, Set<String>> dependencyGraph = new HashMap<>();
        
        for (PlanStep step : steps) {
            dependencyGraph.put(step.getStepId(), 
                step.getDependsOn() != null ? new HashSet<>(step.getDependsOn()) : new HashSet<>());
        }
        
        // Simple cycle detection using DFS
        Set<String> visited = new HashSet<>();
        Set<String> recursionStack = new HashSet<>();
        
        for (String stepId : dependencyGraph.keySet()) {
            if (hasCycle(stepId, dependencyGraph, visited, recursionStack)) {
                return true;
            }
        }
        
        return false;
    }

    private boolean hasCycle(String stepId, Map<String, Set<String>> graph, 
                           Set<String> visited, Set<String> recursionStack) {
        if (recursionStack.contains(stepId)) {
            return true;
        }
        
        if (visited.contains(stepId)) {
            return false;
        }
        
        visited.add(stepId);
        recursionStack.add(stepId);
        
        Set<String> dependencies = graph.get(stepId);
        if (dependencies != null) {
            for (String dep : dependencies) {
                if (hasCycle(dep, graph, visited, recursionStack)) {
                    return true;
                }
            }
        }
        
        recursionStack.remove(stepId);
        return false;
    }

    public List<PlanStep> getExecutableSteps(List<PlanStep> steps, Set<String> completedStepIds) {
        return steps.stream()
                .filter(step -> PlanStep.STATUS_PENDING.equals(step.getStatus()))
                .filter(step -> step.getDependsOn() == null || 
                              step.getDependsOn().isEmpty() ||
                              completedStepIds.containsAll(step.getDependsOn()))
                .collect(Collectors.toList());
    }

    public List<List<PlanStep>> getParallelGroups(List<PlanStep> steps) {
        List<List<PlanStep>> groups = new ArrayList<>();
        Set<String> processedStepIds = new HashSet<>();
        
        while (processedStepIds.size() < steps.size()) {
            List<PlanStep> currentGroup = steps.stream()
                    .filter(step -> !processedStepIds.contains(step.getStepId()))
                    .filter(step -> step.getDependsOn() == null || 
                                  step.getDependsOn().isEmpty() ||
                                  processedStepIds.containsAll(step.getDependsOn()))
                    .filter(PlanStep::isParallelizable)
                    .collect(Collectors.toList());
            
            if (currentGroup.isEmpty()) {
                // Add one non-parallelizable step
                Optional<PlanStep> nextStep = steps.stream()
                        .filter(step -> !processedStepIds.contains(step.getStepId()))
                        .filter(step -> step.getDependsOn() == null || 
                                      step.getDependsOn().isEmpty() ||
                                      processedStepIds.containsAll(step.getDependsOn()))
                        .findFirst();
                
                if (nextStep.isPresent()) {
                    currentGroup.add(nextStep.get());
                } else {
                    break; // No more executable steps
                }
            }
            
            groups.add(currentGroup);
            currentGroup.forEach(step -> processedStepIds.add(step.getStepId()));
        }
        
        return groups;
    }
}