package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.SystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import com.baseagent.service.SystemRegistryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Rule-based system selector using keyword matching
 */
@Component
@Slf4j
public class RuleBasedSystemSelector implements SystemSelector {

    @Autowired
    private SystemRegistryService systemRegistry;

    @Override
    public SelectorResponse select(SelectorRequest request) {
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
                return SelectorResponse.success(candidates.get(0), 1.0, SelectorResponse.SelectionMethod.RULE_BASED);
            }

            // Keyword-based matching
            return ruleMatch(request, candidates);

        } catch (Exception e) {
            log.error("Rule-based selection failed: {}", e.getMessage(), e);
            return SelectorResponse.error("Rule-based selection failed: " + e.getMessage());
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
    public int getPriority() {
        return 100; // Lower priority (fallback)
    }

    private SelectorResponse ruleMatch(SelectorRequest request, List<SystemManifest> systems) {
        String userInput = request.getUserInput().toLowerCase();

        // Find by keyword match
        List<SystemManifest> matches = systems.stream()
                .filter(sys -> sys.getKeywords() != null && !sys.getKeywords().isEmpty())
                .filter(sys -> sys.getKeywords().stream()
                        .anyMatch(k -> userInput.contains(k.toLowerCase())))
                .collect(Collectors.toList());

        if (matches.isEmpty()) {
            // Return first system as default fallback
            SystemManifest defaultSystem = systems.stream().findFirst().orElse(null);
            if (defaultSystem != null) {
                return SelectorResponse.fallback(defaultSystem, 0.0, SelectorResponse.SelectionMethod.DEFAULT_FALLBACK);
            }
            return SelectorResponse.error("No matching systems found");
        }

        if (matches.size() == 1) {
            return SelectorResponse.success(matches.get(0), 0.7, SelectorResponse.SelectionMethod.RULE_BASED);
        }

        // Multiple matches - return the one with most keyword hits
        SystemManifest bestMatch = matches.stream()
                .max(Comparator.comparingInt(sys ->
                        (int) sys.getKeywords().stream()
                                .filter(k -> userInput.contains(k.toLowerCase()))
                                .count()))
                .orElse(matches.get(0));

        // Calculate confidence based on keyword match ratio
        double confidence = calculateKeywordConfidence(userInput, bestMatch);

        return SelectorResponse.success(bestMatch, confidence, SelectorResponse.SelectionMethod.RULE_BASED);
    }

    private double calculateKeywordConfidence(String userInput, SystemManifest system) {
        if (system.getKeywords() == null || system.getKeywords().isEmpty()) {
            return 0.0;
        }

        long matchedKeywords = system.getKeywords().stream()
                .filter(k -> userInput.contains(k.toLowerCase()))
                .count();

        return (double) matchedKeywords / system.getKeywords().size();
    }
}
