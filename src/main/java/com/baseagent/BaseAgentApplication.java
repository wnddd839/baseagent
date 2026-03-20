package com.baseagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.baseagent.config.PlannerConfig;

@SpringBootApplication
@EnableConfigurationProperties(PlannerConfig.class)
public class BaseAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(BaseAgentApplication.class, args);
    }
}
