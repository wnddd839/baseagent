package com.baseagent.resilience.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ResilienceConfig 单元测试
 */
class ResilienceConfigTest {

    @Nested
    @DisplayName("默认配置测试")
    class DefaultConfigTests {

        @Test
        @DisplayName("defaultConfig 应创建有效的默认配置")
        void shouldCreateDefaultConfig() {
            ResilienceConfig config = ResilienceConfig.defaultConfig();

            assertNotNull(config);
            assertTrue(config.isEnabled());
            assertNotNull(config.getRetry());
            assertNotNull(config.getCircuitBreaker());
            assertNotNull(config.getRateLimiter());
            assertNotNull(config.getTimeout());
        }

        @Test
        @DisplayName("默认重试配置应正确")
        void shouldHaveCorrectDefaultRetryConfig() {
            ResilienceConfig config = ResilienceConfig.defaultConfig();
            ResilienceConfig.RetryConfig retry = config.getRetry();

            assertTrue(retry.isEnabled());
            assertEquals(3, retry.getMaxAttempts());
            assertEquals(1000L, retry.getInitialDelayMs());
            assertEquals(2.0, retry.getBackoffMultiplier());
            assertEquals(30000L, retry.getMaxDelayMs());
            assertTrue(retry.isJitterEnabled());
            assertEquals(0.25, retry.getJitterRatio());
        }

        @Test
        @DisplayName("默认熔断器配置应正确")
        void shouldHaveCorrectDefaultCircuitBreakerConfig() {
            ResilienceConfig config = ResilienceConfig.defaultConfig();
            ResilienceConfig.CircuitBreakerConfig cb = config.getCircuitBreaker();

            assertTrue(cb.isEnabled());
            assertEquals(5, cb.getFailureThreshold());
            assertEquals(60000L, cb.getFailureWindowMs());
            assertEquals(30000L, cb.getOpenDurationMs());
            assertEquals(1, cb.getHalfOpenProbes());
        }

        @Test
        @DisplayName("默认限流器配置应正确")
        void shouldHaveCorrectDefaultRateLimiterConfig() {
            ResilienceConfig config = ResilienceConfig.defaultConfig();
            ResilienceConfig.RateLimiterConfig rl = config.getRateLimiter();

            assertTrue(rl.isEnabled());
            assertEquals(100, rl.getCapacity());
            assertEquals(100.0, rl.getRefillRate());
        }

        @Test
        @DisplayName("默认超时配置应正确")
        void shouldHaveCorrectDefaultTimeoutConfig() {
            ResilienceConfig config = ResilienceConfig.defaultConfig();
            ResilienceConfig.TimeoutConfig timeout = config.getTimeout();

            assertTrue(timeout.isEnabled());
            assertEquals(30000L, timeout.getTimeoutMs());
        }
    }

    @Nested
    @DisplayName("Builder 测试")
    class BuilderTests {

        @Test
        @DisplayName("Builder 应能创建自定义配置")
        void shouldCreateCustomConfig() {
            ResilienceConfig.RetryConfig retryConfig = ResilienceConfig.RetryConfig.builder()
                    .enabled(true)
                    .maxAttempts(5)
                    .initialDelayMs(500L)
                    .backoffMultiplier(1.5)
                    .maxDelayMs(10000L)
                    .jitterEnabled(false)
                    .jitterRatio(0.1)
                    .build();

            ResilienceConfig.CircuitBreakerConfig cbConfig = ResilienceConfig.CircuitBreakerConfig.builder()
                    .enabled(true)
                    .failureThreshold(10)
                    .failureWindowMs(120000L)
                    .openDurationMs(60000L)
                    .halfOpenProbes(3)
                    .build();

            ResilienceConfig.RateLimiterConfig rlConfig = ResilienceConfig.RateLimiterConfig.builder()
                    .enabled(true)
                    .capacity(50)
                    .refillRate(50.0)
                    .build();

            ResilienceConfig.TimeoutConfig timeoutConfig = ResilienceConfig.TimeoutConfig.builder()
                    .enabled(true)
                    .timeoutMs(60000L)
                    .build();

            ResilienceConfig config = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(retryConfig)
                    .circuitBreaker(cbConfig)
                    .rateLimiter(rlConfig)
                    .timeout(timeoutConfig)
                    .build();

            assertTrue(config.isEnabled());
            assertEquals(5, config.getRetry().getMaxAttempts());
            assertEquals(10, config.getCircuitBreaker().getFailureThreshold());
            assertEquals(50, config.getRateLimiter().getCapacity());
            assertEquals(60000L, config.getTimeout().getTimeoutMs());
        }

        @Test
        @DisplayName("Builder 应支持禁用单个组件")
        void shouldSupportDisablingIndividualComponents() {
            ResilienceConfig config = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            assertFalse(config.getRetry().isEnabled());
            assertFalse(config.getCircuitBreaker().isEnabled());
            assertFalse(config.getRateLimiter().isEnabled());
            assertFalse(config.getTimeout().isEnabled());
        }
    }

    @Nested
    @DisplayName("嵌套配置类测试")
    class NestedConfigTests {

        @Test
        @DisplayName("RetryConfig 嵌套类应正常工作")
        void retryConfigShouldWork() {
            ResilienceConfig.RetryConfig config = ResilienceConfig.RetryConfig.builder()
                    .enabled(true)
                    .maxAttempts(10)
                    .initialDelayMs(100L)
                    .backoffMultiplier(2.0)
                    .maxDelayMs(5000L)
                    .jitterEnabled(true)
                    .jitterRatio(0.2)
                    .build();

            assertTrue(config.isEnabled());
            assertEquals(10, config.getMaxAttempts());
            assertEquals(100L, config.getInitialDelayMs());
            assertEquals(2.0, config.getBackoffMultiplier());
            assertEquals(5000L, config.getMaxDelayMs());
            assertTrue(config.isJitterEnabled());
            assertEquals(0.2, config.getJitterRatio());
        }

        @Test
        @DisplayName("CircuitBreakerConfig 嵌套类应正常工作")
        void circuitBreakerConfigShouldWork() {
            ResilienceConfig.CircuitBreakerConfig config = ResilienceConfig.CircuitBreakerConfig.builder()
                    .enabled(true)
                    .failureThreshold(3)
                    .failureWindowMs(30000L)
                    .openDurationMs(15000L)
                    .halfOpenProbes(2)
                    .build();

            assertTrue(config.isEnabled());
            assertEquals(3, config.getFailureThreshold());
            assertEquals(30000L, config.getFailureWindowMs());
            assertEquals(15000L, config.getOpenDurationMs());
            assertEquals(2, config.getHalfOpenProbes());
        }

        @Test
        @DisplayName("RateLimiterConfig 嵌套类应正常工作")
        void rateLimiterConfigShouldWork() {
            ResilienceConfig.RateLimiterConfig config = ResilienceConfig.RateLimiterConfig.builder()
                    .enabled(true)
                    .capacity(200)
                    .refillRate(20.0)
                    .build();

            assertTrue(config.isEnabled());
            assertEquals(200, config.getCapacity());
            assertEquals(20.0, config.getRefillRate());
        }

        @Test
        @DisplayName("TimeoutConfig 嵌套类应正常工作")
        void timeoutConfigShouldWork() {
            ResilienceConfig.TimeoutConfig config = ResilienceConfig.TimeoutConfig.builder()
                    .enabled(true)
                    .timeoutMs(10000L)
                    .build();

            assertTrue(config.isEnabled());
            assertEquals(10000L, config.getTimeoutMs());
        }
    }
}
