package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Plan generation response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanGenerationResponse {

    /**
     * Generated plan ID
     */
    private String planId;

    /**
     * Status of plan generation
     */
    private String status;

    /**
     * Generated plan steps
     */
    private List<PlanStep> steps;

    /**
     * Error message if generation failed
     */
    private String errorMessage;

    /**
     * Planner type used (LLM, SIMPLE, etc.)
     */
    private String plannerType;

    /**
     * Generation metadata
     */
    private Map<String, Object> metadata;

    /**
     * Estimated complexity score (1-10)
     */
    private int complexityScore;

    /**
     * Whether dependencies were analyzed
     */
    private boolean dependenciesAnalyzed;

    /**
     * Whether plan was optimized
     */
    private boolean optimized;

    // Status constants
    public static final String STATUS_SUCCESS = "success";
    public static final String STATUS_FAILED = "failed";
    public static final String STATUS_FALLBACK = "fallback";

    // Planner type constants
    public static final String PLANNER_LLM = "llm";
    public static final String PLANNER_SIMPLE = "simple";
    public static final String PLANNER_HYBRID = "hybrid";
}
