package com.baseagent.dto;

import com.baseagent.model.SystemManifest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CapabilityResponse {

    private String systemId;
    private String systemName;
    private String description;
    private String mode;
    private String capabilitySource;
    private String executionMode;
    private String endpoint;
    private String riskLevel;
    private boolean outputReviewRequired;
    private List<String> keywords;
    private Map<String, Object> inputSchema;
    private Map<String, Object> outputSchema;
    private List<String> operations;

    public static CapabilityResponse fromManifest(SystemManifest manifest) {
        return fromManifest(manifest, null);
    }

    public static CapabilityResponse fromManifest(SystemManifest manifest, String executionMode) {
        return fromManifest(manifest, executionMode, List.of("execute"), null);
    }

    public static CapabilityResponse fromManifest(SystemManifest manifest,
                                                  String executionMode,
                                                  List<String> operations,
                                                  String capabilitySource) {
        return CapabilityResponse.builder()
                .systemId(manifest.getId())
                .systemName(manifest.getName())
                .description(manifest.getDescription())
                .mode(manifest.getMode())
                .capabilitySource(capabilitySource)
                .executionMode(executionMode)
                .endpoint(manifest.getEndpoint())
                .riskLevel(manifest.getRiskLevel())
                .outputReviewRequired(manifest.isOutputReviewRequired())
                .keywords(manifest.getKeywords())
                .inputSchema(manifest.getInputSchema())
                .outputSchema(manifest.getOutputSchema())
                .operations(operations == null || operations.isEmpty() ? List.of("execute") : operations)
                .build();
    }
}
