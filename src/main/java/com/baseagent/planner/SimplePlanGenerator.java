package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Simple plan generator - fallback implementation
 * Creates a single-step plan for basic execution
 */
@Component
@Slf4j
public class SimplePlanGenerator implements PlanGenerator {

    private static final int PRIORITY = 10;

    @Override
    public PlanGenerationResponse generate(PlanGenerationRequest request) {
        log.debug("Generating simple plan for request: {}", request.getUserInput());

        String planId = "plan_" + UUID.randomUUID().toString().substring(0, 8);

        // Create a single step plan
        PlanStep step = PlanStep.builder()
                .stepId("step_1")
                .title("Execute System")
                .description("Execute the requested operation on system: " + request.getSystemName())
                .systemId(request.getSystemId())
                .action("execute")
                .input(Map.of("user_input", request.getUserInput()))
                .status(PlanStep.STATUS_PENDING)
                .stepIndex(0)
                .dependsOn(Collections.emptyList())
                .parallelizable(false)
                .requiresReview("HIGH".equalsIgnoreCase(request.getRiskLevel()))
                .maxRetries(2)
                .timeoutSeconds(60)
                .build();

        return PlanGenerationResponse.builder()
                .planId(planId)
                .status(PlanGenerationResponse.STATUS_SUCCESS)
                .steps(List.of(step))
                .plannerType(PlanGenerationResponse.PLANNER_SIMPLE)
                .complexityScore(1)
                .dependenciesAnalyzed(false)
                .optimized(false)
                .metadata(Map.of(
                        "generator", "SimplePlanGenerator",
                        "description", "Single-step fallback plan"
                ))
                .build();
    }

    @Override
    public boolean isAvailable() {
        // Simple generator is always available
        return true;
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    @Override
    public String getName() {
        return "Simple Plan Generator";
    }
}
