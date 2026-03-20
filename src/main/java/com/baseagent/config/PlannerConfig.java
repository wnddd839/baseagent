package com.baseagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "planner.llm")
public class PlannerConfig {

    private boolean enabled = true;
    private int timeoutSeconds = 30;
    private int maxRetries = 2;
    private boolean fallbackOnError = true;
    private int maxSteps = 10;
}
