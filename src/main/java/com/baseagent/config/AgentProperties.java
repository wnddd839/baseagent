package com.baseagent.config;

import lombok.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "agent")
@Data
public class AgentProperties {

    private String workspace = "./data";
    private String systemsDir = "./systems";
    private String defaultRiskThreshold = "high";
    private int httpConnectTimeoutMs = 3000;
    private int httpReadTimeoutMs = 10000;
    private String apiKey = "";
    private Execution execution = new Execution();

    @Data
    public static class Execution {
        private String mode = "http";
    }
}
