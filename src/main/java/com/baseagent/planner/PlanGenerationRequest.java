package com.baseagent.planner;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Plan generation request DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanGenerationRequest {

    /**
     * User input/request description
     */
    private String userInput;

    /**
     * Target system ID for execution
     */
    private String systemId;

    /**
     * System manifest/name
     */
    private String systemName;

    /**
     * System description
     */
    private String systemDescription;

    /**
     * System risk level
     */
    private String riskLevel;

    /**
     * Available actions for the system
     */
    private List<String> availableActions;

    /**
     * Input schema for the system
     */
    private Map<String, Object> inputSchema;

    /**
     * Output schema for the system
     */
    private Map<String, Object> outputSchema;

    /**
     * Context information for planning
     */
    private Map<String, Object> context;

    /**
     * Maximum number of steps allowed
     */
    @Builder.Default
    private int maxSteps = 10;

    /**
     * Whether to enable dependency analysis
     */
    @Builder.Default
    private boolean analyzeDependencies = true;

    /**
     * Whether to enable plan optimization
     */
    @Builder.Default
    private boolean optimizePlan = true;

    /**
     * Previous execution history (for re-planning)
     */
    private List<Map<String, Object>> executionHistory;

    /**
     * Parent plan ID (for sub-planning)
     */
    private String parentPlanId;
}
