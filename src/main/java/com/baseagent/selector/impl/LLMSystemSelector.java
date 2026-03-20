package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.SystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import com.baseagent.service.SystemRegistryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * LLM-enhanced system selector for semantic matching
 */
@Component
@Slf4j
public class LLMSystemSelector implements SystemSelector {

    @Autowired(required = false)
    private ChatClient chatClient;

    @Autowired
    private SystemRegistryService systemRegistry;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired(required = false)
    private SystemPromptTemplate selectorSystemPrompt;

    @Autowired(required = false)
    private PromptTemplate selectorUserPrompt;

    @Value("${selector.semantic-enabled:true}")
    private boolean semanticEnabled;

    @Value("${selector.confidence-threshold:0.8}")
    private double confidenceThreshold;

    @Value("${selector.max-candidates:3}")
    private int maxCandidates;

    @Override
    public SelectorResponse select(SelectorRequest request) {
        if (!isLlmAvailable()) {
            log.debug("LLM not available, cannot perform semantic matching");
            return null;
        }

        try {
            // Get all systems
            List<SystemManifest> allSystems = systemRegistry.getAllSystems();

            // Apply pre-filtering
            List<SystemManifest> candidates = preFilter(allSystems, request);
            if (candidates.isEmpty()) {
                log.warn("No systems available after pre-filtering");
                return SelectorResponse.error("No matching systems found");
            }

            // If only one system, return directly
            if (candidates.size() == 1) {
                return SelectorResponse.success(candidates.get(0), 1.0, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            }

            // Use LLM to match
            return llmMatch(request, candidates);

        } catch (Exception e) {
            log.error("LLM selection failed: {}", e.getMessage(), e);
            return null; // Signal fallback needed
        }
    }

    @Override
    public List<SystemManifest> preFilter(List<SystemManifest> systems, SelectorRequest request) {
        return systems.stream()
                .filter(sys -> {
                    // Filter by system IDs if specified
                    if (request.getSystemIds() != null && !request.getSystemIds().isEmpty()) {
                        if (!request.getSystemIds().contains(sys.getId())) {
                            return false;
                        }
                    }
                    // Filter by risk level if specified
                    if (request.getRiskLevel() != null && !request.getRiskLevel().isEmpty()) {
                        if (!request.getRiskLevel().equalsIgnoreCase(sys.getRiskLevel())) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
    }

    @Override
    public boolean supportsSemantic() {
        return true;
    }

    @Override
    public int getPriority() {
        return 10; // High priority (LLM should be tried first)
    }

    private boolean isLlmAvailable() {
        if (chatClient == null) {
            log.debug("ChatClient is not available");
            return false;
        }
        if (!semanticEnabled) {
            log.debug("Semantic matching is disabled");
            return false;
        }
        // Check if prompt templates are available
        if (selectorSystemPrompt == null || selectorUserPrompt == null) {
            log.debug("Prompt templates not configured");
            return false;
        }
        return true;
    }

    private SelectorResponse llmMatch(SelectorRequest request, List<SystemManifest> systems) {
        try {
            // Build system description for LLM
            StringBuilder systemDescriptions = new StringBuilder();
            for (SystemManifest sys : systems) {
                systemDescriptions.append(String.format(
                        "- ID: %s, Name: %s, Description: %s, Keywords: %s%n",
                        sys.getId(),
                        sys.getName(),
                        sys.getDescription() != null ? sys.getDescription() : "",
                        sys.getKeywords() != null ? String.join(", ", sys.getKeywords()) : ""
                ));
            }

            // Build system prompt
            Map<String, Object> systemVars = new HashMap<>();
            systemVars.put("systems", systemDescriptions.toString());
            systemVars.put("maxCandidates", maxCandidates);

            org.springframework.ai.chat.prompt.Prompt systemPrompt = selectorSystemPrompt.create(systemVars);

            // Build user prompt
            Map<String, Object> userVars = new HashMap<>();
            userVars.put("userInput", request.getUserInput());
            userVars.put("context", request.getContext() != null ? request.getContext() : "");

            org.springframework.ai.chat.prompt.Prompt userPrompt = selectorUserPrompt.create(userVars);

            // Call LLM
            String response = chatClient.prompt()
                    .system(systemPrompt.getContents())
                    .user(userPrompt.getContents())
                    .call()
                    .content();

            log.debug("LLM selector response: {}", response);

            // Parse response
            return parseLlmResponse(response, systems, request);

        } catch (Exception e) {
            log.error("LLM matching failed: {}", e.getMessage(), e);
            return null;
        }
    }

    private SelectorResponse parseLlmResponse(String response, List<SystemManifest> systems, SelectorRequest request) {
        try {
            // Extract JSON from response
            String json = extractJson(response);
            Map<String, Object> result = objectMapper.readValue(json, Map.class);

            // Get selected system ID and confidence
            String selectedId = (String) result.get("selected_system_id");
            Double confidence = result.get("confidence") != null
                    ? ((Number) result.get("confidence")).doubleValue()
                    : 0.0;

            // Find selected system
            SystemManifest selected = systems.stream()
                    .filter(s -> s.getId().equals(selectedId))
                    .findFirst()
                    .orElse(null);

            if (selected == null) {
                log.warn("Selected system not found: {}", selectedId);
                return null;
            }

            // Check confidence threshold
            if (confidence >= confidenceThreshold) {
                log.debug("High confidence selection: {} with {}", selected.getId(), confidence);
                return SelectorResponse.success(selected, confidence, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            }

            // Low confidence - return candidates
            log.debug("Low confidence ({}), returning candidates", confidence);
            List<SystemManifest> candidates = extractCandidates(result, systems, request.getMaxCandidates());
            return SelectorResponse.candidates(candidates, confidence, SelectorResponse.SelectionMethod.LLM_SEMANTIC);

        } catch (JsonProcessingException e) {
            log.error("Failed to parse LLM response: {}", e.getMessage());
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<SystemManifest> extractCandidates(Map<String, Object> result, List<SystemManifest> systems, int maxCandidates) {
        List<SystemManifest> candidates = new ArrayList<>();

        // Try to get candidates from response
        List<String> candidateIds = (List<String>) result.get("candidates");
        if (candidateIds != null) {
            for (String id : candidateIds) {
                systems.stream()
                        .filter(s -> s.getId().equals(id))
                        .findFirst()
                        .ifPresent(candidates::add);
                if (candidates.size() >= maxCandidates) break;
            }
        }

        // Fallback: return all systems sorted by keyword match
        if (candidates.isEmpty()) {
            return systems.stream()
                    .limit(maxCandidates)
                    .collect(Collectors.toList());
        }

        return candidates;
    }

    private String extractJson(String response) {
        int start = response.indexOf("{");
        int end = response.lastIndexOf("}");
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }
        return response;
    }
}
