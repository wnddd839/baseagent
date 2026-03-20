package com.baseagent.model;

import lombok.*;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemManifest {

    private String id;
    private String name;
    private String description;
    private List<String> keywords;
    private String mode;  // json_file or http
    private String endpoint;
    private Map<String, Object> inputSchema;
    private Map<String, Object> outputSchema;
    private String riskLevel;  // low, medium, high
    private boolean outputReviewRequired;
    private String startupCommand;
    private String shutdownCommand;
    private Integer timeoutSeconds;

    // Risk level constants
    public static final String RISK_LOW = "low";
    public static final String RISK_MEDIUM = "medium";
    public static final String RISK_HIGH = "high";

    // Mode constants
    public static final String MODE_JSON_FILE = "json_file";
    public static final String MODE_HTTP = "http";
}
