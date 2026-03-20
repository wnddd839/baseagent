package com.baseagent.service;

import com.baseagent.config.AgentProperties;
import com.baseagent.dto.CapabilityResponse;
import com.baseagent.mcp.McpClient;
import com.baseagent.model.SystemManifest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CapabilitiesService Unit Tests")
class CapabilitiesServiceTest {

    @Mock
    private SystemRegistryService systemRegistryService;

    @Mock
    private McpClient mcpClient;

    @Spy
    private AgentProperties agentProperties = new AgentProperties();

    @InjectMocks
    private CapabilitiesService capabilitiesService;

    @BeforeEach
    void setUp() {
        agentProperties.getExecution().setMode("http");
    }

    @Test
    @DisplayName("listCapabilities should return all systems when no filter")
    void listCapabilities_shouldReturnAllSystems_whenNoFilter() {
        SystemManifest system = SystemManifest.builder()
                .id("mail_triage")
                .name("Mail Triage")
                .mode("http")
                .riskLevel("medium")
                .inputSchema(java.util.Map.of("type", "object"))
                .outputSchema(java.util.Map.of("type", "object"))
                .build();

        when(systemRegistryService.getAllSystems()).thenReturn(List.of(system));

        List<CapabilityResponse> result = capabilitiesService.listCapabilities(null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSystemId()).isEqualTo("mail_triage");
        assertThat(result.get(0).getExecutionMode()).isEqualTo("http");
        assertThat(result.get(0).getCapabilitySource()).isEqualTo("http");
        assertThat(result.get(0).getOperations()).containsExactly("execute");
        verify(mcpClient, never()).toolsList(anyString());
    }

    @Test
    @DisplayName("listCapabilities should return one system when filter provided")
    void listCapabilities_shouldReturnOne_whenFilterProvided() {
        agentProperties.getExecution().setMode("mcp");

        SystemManifest system = SystemManifest.builder()
                .id("mail_triage")
                .name("Mail Triage")
            .mode("mcp")
            .endpoint("http://mcp.local")
                .riskLevel("medium")
                .inputSchema(java.util.Map.of("type", "object"))
                .outputSchema(java.util.Map.of("type", "object"))
                .build();

        when(systemRegistryService.getSystem("mail_triage")).thenReturn(Optional.of(system));
        when(mcpClient.toolsList("http://mcp.local")).thenReturn(Map.of(
            "status", "success",
            "tools", List.of(
                Map.of("name", "execute"),
                Map.of("name", "summarize")
            )
        ));

        List<CapabilityResponse> result = capabilitiesService.listCapabilities("mail_triage");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSystemName()).isEqualTo("Mail Triage");
        assertThat(result.get(0).getExecutionMode()).isEqualTo("mcp");
        assertThat(result.get(0).getCapabilitySource()).isEqualTo("mcp");
        assertThat(result.get(0).getOperations()).containsExactly("execute", "summarize");
    }

    @Test
    @DisplayName("listCapabilities should return empty when filter not found")
    void listCapabilities_shouldReturnEmpty_whenFilterNotFound() {
        when(systemRegistryService.getSystem("missing")).thenReturn(Optional.empty());

        List<CapabilityResponse> result = capabilitiesService.listCapabilities("missing");

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("listCapabilities should fallback to execute when MCP toolsList fails")
    void listCapabilities_shouldFallbackToExecute_whenMcpToolsListFails() {
        agentProperties.getExecution().setMode("hybrid");

        SystemManifest system = SystemManifest.builder()
                .id("mail_triage")
                .name("Mail Triage")
                .mode("mcp")
                .endpoint("http://mcp.local")
                .riskLevel("medium")
                .inputSchema(java.util.Map.of("type", "object"))
                .outputSchema(java.util.Map.of("type", "object"))
                .build();

        when(systemRegistryService.getAllSystems()).thenReturn(List.of(system));
        when(mcpClient.toolsList("http://mcp.local")).thenReturn(Map.of(
                "status", "error",
                "error", "timeout"
        ));

        List<CapabilityResponse> result = capabilitiesService.listCapabilities(null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getExecutionMode()).isEqualTo("hybrid");
        assertThat(result.get(0).getCapabilitySource()).isEqualTo("mcp");
        assertThat(result.get(0).getOperations()).containsExactly("execute");
    }
}
