package com.baseagent.resilience.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 弹性配置
 * 包含所有弹性组件的配置
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResilienceConfig {

    /**
     * 重试配置
     */
    private RetryConfig retry;

    /**
     * 熔断器配置
     */
    private CircuitBreakerConfig circuitBreaker;

    /**
     * 限流器配置
     */
    private RateLimiterConfig rateLimiter;

    /**
     * 超时配置
     */
    private TimeoutConfig timeout;

    /**
     * 是否启用弹性功能
     */
    private boolean enabled;

    /**
     * 重试配置
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RetryConfig {
        /**
         * 是否启用重试
         */
        private boolean enabled;

        /**
         * 最大重试次数
         */
        private int maxAttempts;

        /**
         * 初始延迟（毫秒）
         */
        private long initialDelayMs;

        /**
         * 退避倍数
         */
        private double backoffMultiplier;

        /**
         * 最大延迟（毫秒）
         */
        private long maxDelayMs;

        /**
         * 是否启用抖动
         */
        private boolean jitterEnabled;

        /**
         * 抖动比例
         */
        private double jitterRatio;
    }

    /**
     * 熔断器配置
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CircuitBreakerConfig {
        /**
         * 是否启用熔断器
         */
        private boolean enabled;

        /**
         * 失败阈值
         */
        private int failureThreshold;

        /**
         * 失败窗口（毫秒）
         */
        private long failureWindowMs;

        /**
         * 打开持续时间（毫秒）
         */
        private long openDurationMs;

        /**
         * 半开探测次数
         */
        private int halfOpenProbes;
    }

    /**
     * 限流器配置
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RateLimiterConfig {
        /**
         * 是否启用限流器
         */
        private boolean enabled;

        /**
         * 桶容量
         */
        private int capacity;

        /**
         * 填充速率（每秒）
         */
        private double refillRate;
    }

    /**
     * 超时配置
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TimeoutConfig {
        /**
         * 是否启用超时
         */
        private boolean enabled;

        /**
         * 超时时间（毫秒）
         */
        private long timeoutMs;
    }

    /**
     * 创建默认配置
     * @return 默认配置
     */
    public static ResilienceConfig defaultConfig() {
        return ResilienceConfig.builder()
                .enabled(true)
                .retry(RetryConfig.builder()
                        .enabled(true)
                        .maxAttempts(3)
                        .initialDelayMs(1000L)
                        .backoffMultiplier(2.0)
                        .maxDelayMs(30000L)
                        .jitterEnabled(true)
                        .jitterRatio(0.25)
                        .build())
                .circuitBreaker(CircuitBreakerConfig.builder()
                        .enabled(true)
                        .failureThreshold(5)
                        .failureWindowMs(60000L)
                        .openDurationMs(30000L)
                        .halfOpenProbes(1)
                        .build())
                .rateLimiter(RateLimiterConfig.builder()
                        .enabled(true)
                        .capacity(100)
                        .refillRate(100.0)
                        .build())
                .timeout(TimeoutConfig.builder()
                        .enabled(true)
                        .timeoutMs(30000L)
                        .build())
                .build();
    }
}
