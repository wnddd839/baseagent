package com.baseagent.controller;

import com.baseagent.dto.CapabilityResponse;
import com.baseagent.service.CapabilitiesService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CapabilitiesController Unit Tests")
class CapabilitiesControllerTest {

    @InjectMocks
    private CapabilitiesController controller;

    @Mock
    private CapabilitiesService capabilitiesService;

    @Test
    @DisplayName("getCapabilities should return all capabilities when no filter")
    void getCapabilities_shouldReturnAllCapabilities_whenNoFilter() {
        // Given
        CapabilityResponse cap = CapabilityResponse.builder()
                .systemId("test-system")
                .systemName("Test System")
                .description("Test description")
                .build();
        when(capabilitiesService.listCapabilities(null)).thenReturn(List.of(cap));

        // When
        ResponseEntity<List<CapabilityResponse>> response = controller.getCapabilities(null);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
    }

    @Test
    @DisplayName("getCapabilities should filter by systemId")
    void getCapabilities_shouldFilterBySystemId() {
        // Given
        CapabilityResponse cap = CapabilityResponse.builder()
                .systemId("test-system")
                .systemName("Test System")
                .build();
        when(capabilitiesService.listCapabilities("test-system")).thenReturn(List.of(cap));

        // When
        ResponseEntity<List<CapabilityResponse>> response = controller.getCapabilities("test-system");

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).hasSize(1);
        assertThat(response.getBody().get(0).getSystemId()).isEqualTo("test-system");
    }
}
