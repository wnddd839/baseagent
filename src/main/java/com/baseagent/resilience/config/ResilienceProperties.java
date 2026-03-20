package com.baseagent.resilience.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 弹性配置属性
 * 从 application.yml 读取配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "baseagent.resilience")
public class ResilienceProperties {

    /**
     * 是否启用弹性功能
     */
    private boolean enabled = true;

    /**
     * 全局配置
     */
    private GlobalConfig global = new GlobalConfig();

    /**
     * 系统级别配置
     */
    private Map<String, SystemConfig> systems = new HashMap<>();

    /**
     * 全局配置
     */
    @Data
    public static class GlobalConfig {
        /**
         * 重试配置
         */
        private Retry retry = new Retry();

        /**
         * 熔断器配置
         */
        private CircuitBreaker circuitBreaker = new CircuitBreaker();

        /**
         * 限流器配置
         */
        private RateLimiter rateLimiter = new RateLimiter();

        /**
         * 超时配置
         */
        private Timeout timeout = new Timeout();
    }

    /**
     * 系统级别配置
     */
    @Data
    public static class SystemConfig {
        /**
         * 是否启用弹性功能
         */
        private Boolean enabled;

        /**
         * 重试配置
         */
        private Retry retry;

        /**
         * 熔断器配置
         */
        private CircuitBreaker circuitBreaker;

        /**
         * 限流器配置
         */
        private RateLimiter rateLimiter;

        /**
         * 超时配置
         */
        private Timeout timeout;
    }

    /**
     * 重试配置
     */
    @Data
    public static class Retry {
        private boolean enabled = true;
        private int maxAttempts = 3;
        private long initialDelayMs = 1000L;
        private double backoffMultiplier = 2.0;
        private long maxDelayMs = 30000L;
        private boolean jitterEnabled = true;
        private double jitterRatio = 0.25;
    }

    /**
     * 熔断器配置
     */
    @Data
    public static class CircuitBreaker {
        private boolean enabled = true;
        private int failureThreshold = 5;
        private long failureWindowMs = 60000L;
        private long openDurationMs = 30000L;
        private int halfOpenProbes = 1;
    }

    /**
     * 限流器配置
     */
    @Data
    public static class RateLimiter {
        private boolean enabled = true;
        private int capacity = 100;
        private double refillRate = 100.0;
    }

    /**
     * 超时配置
     */
    @Data
    public static class Timeout {
        private boolean enabled = true;
        private long timeoutMs = 30000L;
    }

    /**
     * 获取系统配置，如果不存在则返回全局配置
     * @param systemId 系统ID
     * @return 弹性配置
     */
    public ResilienceConfig getConfigForSystem(String systemId) {
        SystemConfig systemConfig = systems.get(systemId);
        if (systemConfig == null) {
            return buildConfigFromGlobal();
        }
        return buildConfigFromSystem(systemConfig);
    }

    /**
     * 从全局配置构建
     */
    private ResilienceConfig buildConfigFromGlobal() {
        return ResilienceConfig.builder()
                .enabled(enabled)
                .retry(buildRetryConfig(global.getRetry()))
                .circuitBreaker(buildCircuitBreakerConfig(global.getCircuitBreaker()))
                .rateLimiter(buildRateLimiterConfig(global.getRateLimiter()))
                .timeout(buildTimeoutConfig(global.getTimeout()))
                .build();
    }

    /**
     * 从系统配置构建
     */
    private ResilienceConfig buildConfigFromSystem(SystemConfig systemConfig) {
        ResilienceConfig.ResilienceConfigBuilder builder = ResilienceConfig.builder();

        // 启用状态
        builder.enabled(systemConfig.getEnabled() != null ? systemConfig.getEnabled() : enabled);

        // 重试配置
        if (systemConfig.getRetry() != null) {
            builder.retry(buildRetryConfig(systemConfig.getRetry()));
        } else {
            builder.retry(buildRetryConfig(global.getRetry()));
        }

        // 熔断器配置
        if (systemConfig.getCircuitBreaker() != null) {
            builder.circuitBreaker(buildCircuitBreakerConfig(systemConfig.getCircuitBreaker()));
        } else {
            builder.circuitBreaker(buildCircuitBreakerConfig(global.getCircuitBreaker()));
        }

        // 限流器配置
        if (systemConfig.getRateLimiter() != null) {
            builder.rateLimiter(buildRateLimiterConfig(systemConfig.getRateLimiter()));
        } else {
            builder.rateLimiter(buildRateLimiterConfig(global.getRateLimiter()));
        }

        // 超时配置
        if (systemConfig.getTimeout() != null) {
            builder.timeout(buildTimeoutConfig(systemConfig.getTimeout()));
        } else {
            builder.timeout(buildTimeoutConfig(global.getTimeout()));
        }

        return builder.build();
    }

    private ResilienceConfig.RetryConfig buildRetryConfig(Retry retry) {
        return ResilienceConfig.RetryConfig.builder()
                .enabled(retry.isEnabled())
                .maxAttempts(retry.getMaxAttempts())
                .initialDelayMs(retry.getInitialDelayMs())
                .backoffMultiplier(retry.getBackoffMultiplier())
                .maxDelayMs(retry.getMaxDelayMs())
                .jitterEnabled(retry.isJitterEnabled())
                .jitterRatio(retry.getJitterRatio())
                .build();
    }

    private ResilienceConfig.CircuitBreakerConfig buildCircuitBreakerConfig(CircuitBreaker cb) {
        return ResilienceConfig.CircuitBreakerConfig.builder()
                .enabled(cb.isEnabled())
                .failureThreshold(cb.getFailureThreshold())
                .failureWindowMs(cb.getFailureWindowMs())
                .openDurationMs(cb.getOpenDurationMs())
                .halfOpenProbes(cb.getHalfOpenProbes())
                .build();
    }

    private ResilienceConfig.RateLimiterConfig buildRateLimiterConfig(RateLimiter rl) {
        return ResilienceConfig.RateLimiterConfig.builder()
                .enabled(rl.isEnabled())
                .capacity(rl.getCapacity())
                .refillRate(rl.getRefillRate())
                .build();
    }

    private ResilienceConfig.TimeoutConfig buildTimeoutConfig(Timeout timeout) {
        return ResilienceConfig.TimeoutConfig.builder()
                .enabled(timeout.isEnabled())
                .timeoutMs(timeout.getTimeoutMs())
                .build();
    }
}
