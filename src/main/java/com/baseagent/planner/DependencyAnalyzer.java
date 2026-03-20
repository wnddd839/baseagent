package com.baseagent.planner;

import com.baseagent.model.PlanStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Analyzes and resolves dependencies between plan steps
 */
@Component
@Slf4j
public class DependencyAnalyzer {

    /**
     * Analyze and update dependencies in the plan
     *
     * @param steps the plan steps to analyze
     * @return steps with resolved dependencies
     */
    public List<PlanStep> analyzeDependencies(List<PlanStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return steps;
        }

        log.debug("Analyzing dependencies for {} steps", steps.size());

        // Build dependency graph
        Map<String, PlanStep> stepMap = new LinkedHashMap<>();
        for (PlanStep step : steps) {
            stepMap.put(step.getStepId(), step);
        }

        // Validate and resolve dependencies
        for (PlanStep step : steps) {
            if (step.getDependsOn() != null && !step.getDependsOn().isEmpty()) {
                // Validate all dependencies exist
                for (String depId : step.getDependsOn()) {
                    if (!stepMap.containsKey(depId)) {
                        log.warn("Step {} references unknown dependency: {}", step.getStepId(), depId);
                    }
                }

                // Ensure step index is correct based on dependencies
                resolveStepIndex(step, stepMap);
            }
        }

        // Detect implicit dependencies based on data flow
        detectImplicitDependencies(steps);

        // Topologically sort steps
        return topologicalSort(steps);
    }

    /**
     * Detect implicit dependencies based on output/input bindings
     */
    private void detectImplicitDependencies(List<PlanStep> steps) {
        for (int i = 0; i < steps.size(); i++) {
            PlanStep currentStep = steps.get(i);
            Map<String, Object> input = currentStep.getInput();

            if (input == null) continue;

            // Check for output references like ${step_1.output}
            for (Object value : input.values()) {
                if (value instanceof String) {
                    String strValue = (String) value;
                    if (strValue.startsWith("${") && strValue.contains(".output")) {
                        String refStepId = extractStepReference(strValue);
                        if (refStepId != null && !currentStep.getDependsOn().contains(refStepId)) {
                            // Add implicit dependency
                            List<String> deps = new ArrayList<>(
                                    currentStep.getDependsOn() != null ?
                                            currentStep.getDependsOn() : Collections.emptyList()
                            );
                            deps.add(refStepId);
                            currentStep.setDependsOn(deps);
                            log.debug("Added implicit dependency: {} -> {}", refStepId, currentStep.getStepId());
                        }
                    }
                }
            }
        }
    }

    private String extractStepReference(String value) {
        // Extract step ID from ${step_1.output} pattern
        int start = value.indexOf("${") + 2;
        int end = value.indexOf(".output");
        if (start > 1 && end > start) {
            return value.substring(start, end);
        }
        return null;
    }

    /**
     * Resolve step index based on dependencies
     */
    private void resolveStepIndex(PlanStep step, Map<String, PlanStep> stepMap) {
        if (step.getDependsOn() == null || step.getDependsOn().isEmpty()) {
            return;
        }

        int maxDepIndex = -1;
        for (String depId : step.getDependsOn()) {
            PlanStep depStep = stepMap.get(depId);
            if (depStep != null && depStep.getStepIndex() >= maxDepIndex) {
                maxDepIndex = depStep.getStepIndex();
            }
        }

        if (maxDepIndex >= 0 && step.getStepIndex() <= maxDepIndex) {
            step.setStepIndex(maxDepIndex + 1);
        }
    }

    /**
     * Topological sort of steps based on dependencies
     */
    private List<PlanStep> topologicalSort(List<PlanStep> steps) {
        Map<String, PlanStep> stepMap = new LinkedHashMap<>();
        for (PlanStep step : steps) {
            stepMap.put(step.getStepId(), step);
        }

        // Calculate in-degree for each step
        Map<String, Integer> inDegree = new HashMap<>();
        for (PlanStep step : steps) {
            inDegree.put(step.getStepId(), 0);
        }

        for (PlanStep step : steps) {
            List<String> deps = step.getDependsOn();
            if (deps != null) {
                for (String dep : deps) {
                    if (inDegree.containsKey(dep)) {
                        inDegree.merge(step.getStepId(), 1, Integer::sum);
                    }
                }
            }
        }

        // Find steps with no dependencies
        Queue<String> queue = inDegree.entrySet().stream()
                .filter(e -> e.getValue() == 0)
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(LinkedList::new));

        // Process in topological order
        List<PlanStep> sorted = new ArrayList<>();
        while (!queue.isEmpty()) {
            String stepId = queue.poll();
            PlanStep step = stepMap.get(stepId);
            if (step != null) {
                sorted.add(step);

                // Reduce in-degree for dependent steps
                for (PlanStep s : steps) {
                    List<String> deps = s.getDependsOn();
                    if (deps != null && deps.contains(stepId)) {
                        int newDegree = inDegree.get(s.getStepId()) - 1;
                        inDegree.put(s.getStepId(), newDegree);
                        if (newDegree == 0) {
                            queue.add(s.getStepId());
                        }
                    }
                }
            }
        }

        // Check for cycles
        if (sorted.size() != steps.size()) {
            log.warn("Circular dependency detected, returning original order");
            return steps;
        }

        // Update step indices
        for (int i = 0; i < sorted.size(); i++) {
            sorted.get(i).setStepIndex(i);
        }

        return sorted;
    }

    /**
     * Find steps that can run in parallel
     */
    public List<List<PlanStep>> findParallelGroups(List<PlanStep> steps) {
        List<PlanStep> analyzed = analyzeDependencies(steps);
        List<List<PlanStep>> groups = new ArrayList<>();

        Set<String> completed = new HashSet<>();
        while (completed.size() < analyzed.size()) {
            List<PlanStep> group = new ArrayList<>();

            for (PlanStep step : analyzed) {
                if (completed.contains(step.getStepId())) {
                    continue;
                }

                // Check if all dependencies are completed
                List<String> deps = step.getDependsOn();
                if (deps == null || deps.isEmpty() || completed.containsAll(deps)) {
                    if (step.isParallelizable()) {
                        group.add(step);
                    } else if (group.isEmpty()) {
                        // Non-parallelizable step must be alone in its group
                        group.add(step);
                        break;
                    }
                }
            }

            if (group.isEmpty()) {
                break;
            }

            groups.add(group);
            group.forEach(s -> completed.add(s.getStepId()));
        }

        return groups;
    }
}
