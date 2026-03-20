package com.baseagent.controller;

import com.baseagent.dto.CreateSystemRequest;
import com.baseagent.dto.SystemResponse;
import com.baseagent.dto.UpdateSystemRequest;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.SystemRegistryService;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SystemRegistrationController Unit Tests")
class SystemRegistrationControllerTest {

    @InjectMocks
    private SystemRegistrationController controller;

    @Mock
    private SystemRegistryService systemRegistryService;

    private SystemManifest testManifest;

    @BeforeEach
    void setUp() {
        testManifest = SystemManifest.builder()
                .id("test-system")
                .name("Test System")
                .description("Test description")
                .keywords(List.of("test", "demo"))
                .mode("http")
                .endpoint("http://localhost:8080/execute")
                .riskLevel("low")
                .outputReviewRequired(false)
                .timeoutSeconds(30)
                .build();
    }

    @Test
    @DisplayName("createSystem should return created system")
    void createSystem_shouldReturnCreatedSystem() {
        // Given
        CreateSystemRequest request = CreateSystemRequest.builder()
                .id("test-system")
                .name("Test System")
                .description("Test description")
                .keywords(List.of("test"))
                .mode("http")
                .endpoint("http://localhost:8080/execute")
                .riskLevel("low")
                .build();

        when(systemRegistryService.registerSystem(any(SystemManifest.class))).thenReturn(testManifest);

        // When
        ResponseEntity<SystemResponse> response = controller.createSystem(request);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getId()).isEqualTo("test-system");
        verify(systemRegistryService).registerSystem(any(SystemManifest.class));
    }

    @Test
    @DisplayName("updateSystem should return updated system")
    void updateSystem_shouldReturnUpdatedSystem() {
        // Given
        UpdateSystemRequest request = UpdateSystemRequest.builder()
                .name("Updated System")
                .description("Updated description")
                .riskLevel("medium")
                .build();

        when(systemRegistryService.updateSystem(anyString(), any(SystemManifest.class))).thenReturn(testManifest);

        // When
        ResponseEntity<SystemResponse> response = controller.updateSystem("test-system", request);

        // Then
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        verify(systemRegistryService).updateSystem(eq("test-system"), any(SystemManifest.class));
    }

    @Test
    @DisplayName("deleteSystem should return no content")
    void deleteSystem_shouldReturnNoContent() {
        // Given
        doNothing().when(systemRegistryService).deleteSystem(anyString());

        // When
        ResponseEntity<Void> response = controller.deleteSystem("test-system");

        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(204);
        verify(systemRegistryService).deleteSystem("test-system");
    }
}
