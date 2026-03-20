package com.baseagent.selector.config;

import com.baseagent.service.SystemRegistryService;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * System selector configuration
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "selector")
public class SelectorConfig {

    /**
     * Enable semantic (LLM) matching
     */
    @Data
    public static class SelectorProperties {
        private boolean semanticEnabled = true;
        private double confidenceThreshold = 0.8;
        private int maxCandidates = 3;
        private boolean fallbackEnabled = true;
        private int cacheTtlMinutes = 5;
    }

    private boolean semanticEnabled = true;
    private double confidenceThreshold = 0.8;
    private int maxCandidates = 3;
    private boolean fallbackEnabled = true;
    private int cacheTtlMinutes = 5;

    private SystemRegistryService systemRegistry;
}
