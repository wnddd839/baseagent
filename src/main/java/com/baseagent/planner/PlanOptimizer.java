package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Optimizes execution plans by:
 * - Merging similar steps
 * - Removing redundant steps
 * - Reordering for efficiency
 * - Setting appropriate timeouts and retries
 */
@Component
@Slf4j
public class PlanOptimizer {

    private final DependencyAnalyzer dependencyAnalyzer;

    public PlanOptimizer(DependencyAnalyzer dependencyAnalyzer) {
        this.dependencyAnalyzer = dependencyAnalyzer;
    }

    /**
     * Optimize the given plan steps
     *
     * @param steps the plan steps to optimize
     * @return optimized steps
     */
    public List<PlanStep> optimize(List<PlanStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return steps;
        }

        log.debug("Optimizing {} plan steps", steps.size());

        // First analyze dependencies
        List<PlanStep> analyzed = dependencyAnalyzer.analyzeDependencies(steps);

        // Apply optimization strategies
        List<PlanStep> merged = mergeSimilarSteps(analyzed);
        List<PlanStep> deduped = removeRedundantSteps(merged);
        List<PlanStep> reordered = reorderForEfficiency(deduped);

        // Set default timeouts and retries
        applyDefaults(reordered);

        return reordered;
    }

    /**
     * Merge similar sequential steps into one
     */
    private List<PlanStep> mergeSimilarSteps(List<PlanStep> steps) {
        List<PlanStep> result = new ArrayList<>();
        PlanStep current = null;

        for (PlanStep step : steps) {
            if (current == null) {
                current = step;
                continue;
            }

            // Check if steps can be merged
            if (canMerge(current, step)) {
                // Merge into current step
                current = mergeSteps(current, step);
                log.debug("Merged steps: {} + {}", current.getStepId(), step.getStepId());
            } else {
                result.add(current);
                current = step;
            }
        }

        if (current != null) {
            result.add(current);
        }

        return result;
    }

    private boolean canMerge(PlanStep step1, PlanStep step2) {
        // Can merge if same system and action
        if (!Objects.equals(step1.getSystemId(), step2.getSystemId())) {
            return false;
        }

        // Can merge if both are simple execute actions
        if (!"execute".equals(step1.getAction()) || !"execute".equals(step2.getAction())) {
            return false;
        }

        // Cannot merge if either requires review
        if (step1.isRequiresReview() || step2.isRequiresReview()) {
            return false;
        }

        // Cannot merge if either has dependencies on other steps
        List<String> deps1 = step1.getDependsOn();
        List<String> deps2 = step2.getDependsOn();
        if ((deps1 != null && !deps1.isEmpty()) || (deps2 != null && !deps2.isEmpty())) {
            return false;
        }

        return true;
    }

    private PlanStep mergeSteps(PlanStep step1, PlanStep step2) {
        // Combine inputs
        Map<String, Object> combinedInput = new HashMap<>();
        if (step1.getInput() != null) {
            combinedInput.putAll(step1.getInput());
        }
        if (step2.getInput() != null) {
            combinedInput.putAll(step2.getInput());
        }

        // Update description
        String combinedDesc = step1.getDescription() + "; " + step2.getDescription();

        return PlanStep.builder()
                .stepId(step1.getStepId())
                .title(step1.getTitle())
                .description(combinedDesc)
                .systemId(step1.getSystemId())
                .action(step1.getAction())
                .input(combinedInput)
                .status(PlanStep.STATUS_PENDING)
                .stepIndex(step1.getStepIndex())
                .dependsOn(step1.getDependsOn())
                .parallelizable(false)
                .requiresReview(false)
                .maxRetries(Math.max(step1.getMaxRetries(), step2.getMaxRetries()))
                .timeoutSeconds(step1.getTimeoutSeconds() + step2.getTimeoutSeconds())
                .build();
    }

    /**
     * Remove redundant steps
     */
    private List<PlanStep> removeRedundantSteps(List<PlanStep> steps) {
        Set<String> seenOutputs = new HashSet<>();
        List<PlanStep> result = new ArrayList<>();

        for (PlanStep step : steps) {
            // Skip validation steps that always succeed
            if (isAlwaysPassValidation(step)) {
                log.debug("Skipping always-pass validation step: {}", step.getStepId());
                continue;
            }

            // Skip duplicate steps with same input and output
            String signature = getStepSignature(step);
            if (seenOutputs.contains(signature)) {
                log.debug("Skipping duplicate step: {}", step.getStepId());
                continue;
            }

            seenOutputs.add(signature);
            result.add(step);
        }

        return result;
    }

    private boolean isAlwaysPassValidation(PlanStep step) {
        // Simple heuristic: validation steps with no conditions
        return "validate".equals(step.getAction()) &&
                (step.getInput() == null || step.getInput().isEmpty());
    }

    private String getStepSignature(PlanStep step) {
        StringBuilder sb = new StringBuilder();
        sb.append(step.getSystemId()).append(":");
        sb.append(step.getAction()).append(":");
        if (step.getInput() != null) {
            sb.append(step.getInput().hashCode());
        }
        return sb.toString();
    }

    /**
     * Reorder steps for maximum efficiency
     */
    private List<PlanStep> reorderForEfficiency(List<PlanStep> steps) {
        // Keep original order for simplicity
        // More complex optimization could use execution time estimates and system grouping
        return new ArrayList<>(steps);
    }

    /**
     * Apply default timeout and retry settings
     */
    private void applyDefaults(List<PlanStep> steps) {
        for (PlanStep step : steps) {
            if (step.getMaxRetries() <= 0) {
                step.setMaxRetries(2);
            }
            if (step.getTimeoutSeconds() <= 0) {
                // Default timeout based on action
                step.setTimeoutSeconds(getDefaultTimeout(step.getAction()));
            }
        }
    }

    private int getDefaultTimeout(String action) {
        if (action == null) {
            return 60;
        }
        return switch (action.toLowerCase()) {
            case "analyze" -> 120;
            case "validate" -> 30;
            case "execute" -> 60;
            default -> 60;
        };
    }

    /**
     * Calculate estimated execution time
     */
    public int estimateExecutionTime(List<PlanStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return 0;
        }

        return steps.stream()
                .mapToInt(s -> s.getTimeoutSeconds() > 0 ? s.getTimeoutSeconds() : 60)
                .sum();
    }

    /**
     * Calculate complexity score
     */
    public int calculateComplexity(List<PlanStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return 0;
        }

        int score = 1;

        // Base score on step count
        score += steps.size() / 2;

        // Add score for dependencies
        long depCount = steps.stream()
                .filter(s -> s.getDependsOn() != null && !s.getDependsOn().isEmpty())
                .count();
        score += depCount;

        // Add score for required reviews
        long reviewCount = steps.stream()
                .filter(PlanStep::isRequiresReview)
                .count();
        score += reviewCount * 2;

        // Cap at 10
        return Math.min(10, score);
    }
}
