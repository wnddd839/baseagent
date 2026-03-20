package com.baseagent.service;

import com.baseagent.config.AgentProperties;
import com.baseagent.dto.CapabilityResponse;
import com.baseagent.mcp.McpClient;
import com.baseagent.model.SystemManifest;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class CapabilitiesService {

    private final SystemRegistryService systemRegistryService;
    private final AgentProperties agentProperties;
    private final McpClient mcpClient;

    public List<CapabilityResponse> listCapabilities(String systemId) {
        String executionMode = resolveExecutionMode();

        if (systemId != null && !systemId.isBlank()) {
            return systemRegistryService.getSystem(systemId)
                    .map(manifest -> toCapabilityResponse(manifest, executionMode))
                    .stream()
                    .toList();
        }

        return systemRegistryService.getAllSystems().stream()
                .map(manifest -> toCapabilityResponse(manifest, executionMode))
                .toList();
    }

    private CapabilityResponse toCapabilityResponse(SystemManifest manifest, String executionMode) {
        String capabilitySource = resolveCapabilitySource(manifest, executionMode);
        List<String> operations = resolveOperations(manifest, executionMode);
        return CapabilityResponse.fromManifest(manifest, executionMode, operations, capabilitySource);
    }

    private String resolveCapabilitySource(SystemManifest manifest, String executionMode) {
        String mode = manifest == null ? null : manifest.getMode();
        if (mode == null || mode.isBlank()) {
            return executionMode;
        }

        String normalizedMode = mode.toLowerCase(Locale.ROOT);
        if ("http".equals(normalizedMode) || "mcp".equals(normalizedMode) || "hybrid".equals(normalizedMode)) {
            return normalizedMode;
        }
        return executionMode;
    }

    private List<String> resolveOperations(SystemManifest manifest, String executionMode) {
        if (!"mcp".equals(executionMode) && !"hybrid".equals(executionMode)) {
            return List.of("execute");
        }

        try {
            Map<String, Object> response = mcpClient.toolsList(manifest.getEndpoint());
            if (response == null || "error".equals(String.valueOf(response.get("status"))) || response.containsKey("error")) {
                return List.of("execute");
            }

            List<String> toolNames = extractToolNames(response);
            return toolNames.isEmpty() ? List.of("execute") : toolNames;
        } catch (Exception e) {
            log.warn("Failed to query MCP tools, fallback to execute: systemId={}, endpoint={}, error={}",
                    manifest.getId(), manifest.getEndpoint(), e.getMessage());
            return List.of("execute");
        }
    }

    private List<String> extractToolNames(Map<String, Object> response) {
        Object toolsObj = response.get("tools");
        if (!(toolsObj instanceof List<?> toolsList)) {
            Object nestedResult = response.get("result");
            if (nestedResult instanceof Map<?, ?> nestedMap) {
                toolsObj = nestedMap.get("tools");
            }
        }

        if (!(toolsObj instanceof List<?> toolsList)) {
            return Collections.emptyList();
        }

        List<String> names = new ArrayList<>();
        for (Object tool : toolsList) {
            if (tool instanceof Map<?, ?> toolMap) {
                Object name = toolMap.get("name");
                if (name != null) {
                    String normalizedName = String.valueOf(name).trim();
                    if (!normalizedName.isEmpty()) {
                        names.add(normalizedName);
                    }
                }
            } else if (tool instanceof String toolName && !toolName.isBlank()) {
                names.add(toolName.trim());
            }
        }
        return names;
    }

    private String resolveExecutionMode() {
        if (agentProperties == null || agentProperties.getExecution() == null) {
            return "http";
        }

        String mode = agentProperties.getExecution().getMode();
        if (mode == null || mode.isBlank()) {
            return "http";
        }

        String normalizedMode = mode.toLowerCase(Locale.ROOT);
        if (!"http".equals(normalizedMode) && !"mcp".equals(normalizedMode) && !"hybrid".equals(normalizedMode)) {
            return "http";
        }
        return normalizedMode;
    }

    public SystemManifest requireSystem(String systemId) {
        return systemRegistryService.getSystem(systemId)
                .orElseThrow(() -> new IllegalArgumentException("System not found"));
    }
}
