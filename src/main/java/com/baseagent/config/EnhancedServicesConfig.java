package com.baseagent.config;

import com.baseagent.service.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * 增强服务配置类
 * 用于配置和启用重构后的增强服务
 */
@Configuration
public class EnhancedServicesConfig {

    /**
     * 配置增强的执行服务作为主要实现
     */
    @Bean
    @Primary
    public RefactoredAgentService refactoredAgentService() {
        return new RefactoredAgentService();
    }

    /**
     * 配置增强的规划服务
     */
    @Bean
    @Primary
    public EnhancedPlannerService enhancedPlannerService() {
        return new EnhancedPlannerService();
    }

    /**
     * 配置增强的策略服务
     */
    @Bean
    @Primary
    public EnhancedPolicyService enhancedPolicyService() {
        return new EnhancedPolicyService();
    }

    /**
     * 配置事件服务
     */
    @Bean
    public EventService eventService() {
        return new EventService();
    }
}