package com.baseagent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class CreateSystemRequest {

    @NotBlank(message = "System id cannot be blank")
    private String id;

    @NotBlank(message = "System name cannot be blank")
    private String name;

    private String description;

    @NotEmpty(message = "Keywords cannot be empty")
    private List<String> keywords;

    @NotBlank(message = "Mode cannot be blank")
    @Pattern(regexp = "http|json_file", message = "Mode must be http or json_file")
    private String mode;

    private String endpoint;

    @NotNull(message = "Input schema cannot be null")
    private Map<String, Object> inputSchema;

    @NotNull(message = "Output schema cannot be null")
    private Map<String, Object> outputSchema;

    @NotBlank(message = "Risk level cannot be blank")
    @Pattern(regexp = "low|medium|high", message = "Risk level must be low, medium or high")
    private String riskLevel;

    private boolean outputReviewRequired;

    private String startupCommand;

    private String shutdownCommand;

    @Builder.Default
    private Integer timeoutSeconds = 30;
}
