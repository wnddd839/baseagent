package com.baseagent.service;

import com.baseagent.model.SystemManifest;
import com.baseagent.util.TestDataFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("PolicyService Unit Tests")
class PolicyServiceTest {

    private PolicyService policyService;

    @BeforeEach
    void setUp() {
        policyService = new PolicyService();
    }

    @Test
    @DisplayName("requiresApproval should return true for high risk system")
    void requiresApproval_shouldReturnTrue_forHighRiskSystem() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_HIGH);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "high");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("requiresApproval should return false for low risk system with high threshold")
    void requiresApproval_shouldReturnFalse_forLowRiskWithHighThreshold() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_LOW);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "high");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("requiresApproval should return true for medium risk system with low threshold")
    void requiresApproval_shouldReturnTrue_forMediumRiskWithLowThreshold() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_MEDIUM);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "low");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("requiresApproval should return true for medium risk system with medium threshold")
    void requiresApproval_shouldReturnTrue_forMediumRiskWithMediumThreshold() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_MEDIUM);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "medium");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("requiresApproval should return false for medium risk system with high threshold")
    void requiresApproval_shouldReturnFalse_forMediumRiskWithHighThreshold() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_MEDIUM);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "high");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("requiresApproval should return true for low risk system with low threshold")
    void requiresApproval_shouldReturnTrue_forLowRiskWithLowThreshold() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifestWithRiskLevel("test", SystemManifest.RISK_LOW);
        ReflectionTestUtils.setField(policyService, "riskThreshold", "low");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("requiresApproval should return false for null system")
    void requiresApproval_shouldReturnFalse_forNullSystem() {
        // When
        boolean result = policyService.requiresApproval(null);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("requiresApproval should handle null risk level as low")
    void requiresApproval_shouldHandleNullRiskLevel_asLow() {
        // Given
        SystemManifest system = SystemManifest.builder()
                .id("test")
                .name("Test")
                .riskLevel(null)
                .build();
        ReflectionTestUtils.setField(policyService, "riskThreshold", "high");

        // When
        boolean result = policyService.requiresApproval(system);

        // Then
        assertThat(result).isFalse(); // null risk -> low, threshold is high
    }

    @Test
    @DisplayName("requiresOutputReview should return true when output review required")
    void requiresOutputReview_shouldReturnTrue_whenOutputReviewRequired() {
        // Given
        SystemManifest system = SystemManifest.builder()
                .id("test")
                .name("Test")
                .outputReviewRequired(true)
                .build();

        // When
        boolean result = policyService.requiresOutputReview(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("requiresOutputReview should return false when output review not required")
    void requiresOutputReview_shouldReturnFalse_whenOutputReviewNotRequired() {
        // Given
        SystemManifest system = SystemManifest.builder()
                .id("test")
                .name("Test")
                .outputReviewRequired(false)
                .build();

        // When
        boolean result = policyService.requiresOutputReview(system);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("requiresOutputReview should return false for null system")
    void requiresOutputReview_shouldReturnFalse_forNullSystem() {
        // When
        boolean result = policyService.requiresOutputReview(null);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isAllowed should return true for any system")
    void isAllowed_shouldReturnTrue_forAnySystem() {
        // Given
        SystemManifest system = TestDataFactory.createSystemManifest("test");

        // When
        boolean result = policyService.isAllowed(system);

        // Then
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("isAllowed should return true for null system")
    void isAllowed_shouldReturnTrue_forNullSystem() {
        // When
        boolean result = policyService.isAllowed(null);

        // Then
        assertThat(result).isTrue();
    }
}
