package com.baseagent.selector.dto;

import lombok.*;
import java.util.List;

/**
 * System selector request DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelectorRequest {

    /**
     * User input / query
     */
    private String userInput;

    /**
     * Optional: filter by system IDs
     */
    private List<String> systemIds;

    /**
     * Optional: filter by risk level
     */
    private String riskLevel;

    /**
     * Optional: context for LLM understanding
     */
    private String context;

    /**
     * Whether to use semantic matching (LLM)
     */
    @Builder.Default
    private boolean semanticEnabled = true;

    /**
     * Maximum candidates to return
     */
    @Builder.Default
    private int maxCandidates = 3;
}
