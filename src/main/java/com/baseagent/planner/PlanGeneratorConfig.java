package com.baseagent.planner;

import com.baseagent.config.PlannerConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Configuration for plan generators
 */
@Configuration
@Slf4j
public class PlanGeneratorConfig {

    private final PlannerConfig plannerConfig;

    public PlanGeneratorConfig(PlannerConfig plannerConfig) {
        this.plannerConfig = plannerConfig;
    }

    /**
     * Create a composite plan generator that tries generators in priority order
     */
    @Bean
    @ConditionalOnMissingBean
    public PlanGenerator compositePlanGenerator(List<PlanGenerator> generators) {
        log.info("Configuring composite plan generator with {} generators", generators.size());

        // Sort by priority (higher first)
        generators.sort(Comparator.comparingInt(PlanGenerator::getPriority).reversed());

        // Log configured generators
        generators.forEach(g ->
                log.info("  - {} (priority: {}, available: {})",
                        g.getName(), g.getPriority(), g.isAvailable()));

        return new CompositePlanGenerator(generators, plannerConfig.isFallbackOnError());
    }

    /**
     * Composite plan generator that tries multiple generators
     */
    private static class CompositePlanGenerator implements PlanGenerator {

        private final List<PlanGenerator> generators;
        private final boolean fallbackOnError;

        public CompositePlanGenerator(List<PlanGenerator> generators, boolean fallbackOnError) {
            this.generators = generators;
            this.fallbackOnError = fallbackOnError;
        }

        @Override
        public PlanGenerationResponse generate(PlanGenerationRequest request) {
            for (PlanGenerator generator : generators) {
                if (!generator.isAvailable()) {
                    log.debug("Skipping unavailable generator: {}", generator.getName());
                    continue;
                }

                try {
                    log.debug("Trying generator: {}", generator.getName());
                    PlanGenerationResponse response = generator.generate(request);

                    if (PlanGenerationResponse.STATUS_SUCCESS.equals(response.getStatus())) {
                        log.info("Successfully generated plan using: {}", generator.getName());
                        return response;
                    }

                    log.warn("Generator {} failed: {}", generator.getName(), response.getErrorMessage());

                } catch (Exception e) {
                    log.error("Generator {} threw exception: {}", generator.getName(), e.getMessage());
                }
            }

            // All generators failed
            if (fallbackOnError) {
                log.warn("All generators failed, attempting fallback with SimplePlanGenerator");
                // Try to find SimplePlanGenerator for fallback
                Optional<PlanGenerator> simple = generators.stream()
                        .filter(g -> g instanceof SimplePlanGenerator)
                        .findFirst();

                if (simple.isPresent()) {
                    return simple.get().generate(request);
                }
            }

            return PlanGenerationResponse.builder()
                    .status(PlanGenerationResponse.STATUS_FAILED)
                    .errorMessage("All plan generators failed")
                    .build();
        }

        @Override
        public boolean isAvailable() {
            return generators.stream().anyMatch(PlanGenerator::isAvailable);
        }

        @Override
        public int getPriority() {
            return generators.stream()
                    .mapToInt(PlanGenerator::getPriority)
                    .max()
                    .orElse(0);
        }

        @Override
        public String getName() {
            return "Composite Plan Generator";
        }
    }
}
