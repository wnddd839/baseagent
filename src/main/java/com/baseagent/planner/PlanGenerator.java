package com.baseagent.planner;

/**
 * Plan generator interface for creating execution plans
 */
public interface PlanGenerator {

    /**
     * Generate an execution plan based on the request
     *
     * @param request the plan generation request
     * @return the generated plan response
     */
    PlanGenerationResponse generate(PlanGenerationRequest request);

    /**
     * Check if this generator is available (e.g., LLM is configured)
     *
     * @return true if available, false otherwise
     */
    boolean isAvailable();

    /**
     * Get the priority of this generator (higher = preferred)
     *
     * @return priority value
     */
    int getPriority();

    /**
     * Get the name of this generator
     *
     * @return generator name
     */
    String getName();
}
