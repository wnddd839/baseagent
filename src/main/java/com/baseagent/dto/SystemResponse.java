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
public class SystemResponse {

    private String id;
    private String name;
    private String description;
    private List<String> keywords;
    private String mode;
    private String endpoint;
    private Map<String, Object> inputSchema;
    private Map<String, Object> outputSchema;
    private String riskLevel;
    private boolean outputReviewRequired;
    private String startupCommand;
    private String shutdownCommand;
    private Integer timeoutSeconds;

    public static SystemResponse fromManifest(SystemManifest manifest) {
        return SystemResponse.builder()
                .id(manifest.getId())
                .name(manifest.getName())
                .description(manifest.getDescription())
                .keywords(manifest.getKeywords())
                .mode(manifest.getMode())
                .endpoint(manifest.getEndpoint())
                .inputSchema(manifest.getInputSchema())
                .outputSchema(manifest.getOutputSchema())
                .riskLevel(manifest.getRiskLevel())
                .outputReviewRequired(manifest.isOutputReviewRequired())
                .startupCommand(manifest.getStartupCommand())
                .shutdownCommand(manifest.getShutdownCommand())
                .timeoutSeconds(manifest.getTimeoutSeconds())
                .build();
    }
}
