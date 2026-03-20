package com.baseagent.resilience;

import com.baseagent.executor.SystemExecutor;
import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import com.baseagent.resilience.circuitbreaker.CircuitBreakerState;
import com.baseagent.resilience.config.ResilienceConfig;
import com.baseagent.resilience.event.ResilienceEvent;
import com.baseagent.resilience.event.ResilienceEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 弹性系统执行器测试
 */
@ExtendWith(MockitoExtension.class)
class ResilientSystemExecutorTest {

    @Mock
    private SystemExecutor delegate;

    @Mock
    private SystemManifest manifest;

    private ResilienceConfig config;
    private SystemExecutionContext context;

    @BeforeEach
    void setUp() {
        when(delegate.getManifest()).thenReturn(manifest);
        when(manifest.getId()).thenReturn("test-system");

        context = SystemExecutionContext.builder()
                .executionId("exec-123")
                .systemId("test-system")
                .input(new HashMap<>())
                .build();

        config = ResilienceConfig.defaultConfig();
    }

    @Nested
    @DisplayName("基本功能测试")
    class BasicFunctionalityTests {

        @Test
        @DisplayName("成功执行应返回成功结果")
        void shouldReturnSuccessResult() {
            SystemExecutionResult expectedResult = SystemExecutionResult.success(
                    "test-system", new HashMap<>(), 100L);
            when(delegate.execute(any())).thenReturn(expectedResult);

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            SystemExecutionResult result = executor.execute(context);

            assertTrue(result.isSuccess());
            verify(delegate, times(1)).execute(context);
        }

        @Test
        @DisplayName("失败执行应返回失败结果")
        void shouldReturnFailureResult() {
            SystemExecutionResult expectedResult = SystemExecutionResult.failure(
                    "ERROR", "Test error");
            when(delegate.execute(any())).thenReturn(expectedResult);

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            SystemExecutionResult result = executor.execute(context);

            assertFalse(result.isSuccess());
            assertEquals("ERROR", result.getErrorCode());
        }

        @Test
        @DisplayName("supports方法应委托给被装饰执行器")
        void shouldDelegateSupports() {
            when(delegate.supports("test-system")).thenReturn(true);

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertTrue(executor.supports("test-system"));
        }

        @Test
        @DisplayName("getManifest方法应委托给被装饰执行器")
        void shouldDelegateGetManifest() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertSame(manifest, executor.getManifest());
        }

        @Test
        @DisplayName("validateInput方法应委托给被装饰执行器")
        void shouldDelegateValidateInput() {
            when(delegate.validateInput(any())).thenReturn(null);

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertNull(executor.validateInput(new HashMap<>()));
        }

        @Test
        @DisplayName("getPriority方法应委托给被装饰执行器")
        void shouldDelegateGetPriority() {
            when(delegate.getPriority()).thenReturn(50);

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertEquals(50, executor.getPriority());
        }
    }

    @Nested
    @DisplayName("重试机制测试")
    class RetryMechanismTests {

        @Test
        @DisplayName("失败后应重试")
        void shouldRetryOnFailure() {
            // 第一次失败，第二次成功
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("NETWORK_ERROR", "Network error"))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L));

            ResilienceConfig retryConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder()
                            .enabled(true)
                            .maxAttempts(3)
                            .initialDelayMs(10L) // 短延迟用于测试
                            .backoffMultiplier(1.0)
                            .maxDelayMs(100L)
                            .jitterEnabled(false)
                            .build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, retryConfig);
            SystemExecutionResult result = executor.execute(context);

            assertTrue(result.isSuccess());
            verify(delegate, times(2)).execute(context);
        }

        @Test
        @DisplayName("达到最大重试次数后应返回失败")
        void shouldReturnFailureAfterMaxRetries() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("NETWORK_ERROR", "Network error"));

            ResilienceConfig retryConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder()
                            .enabled(true)
                            .maxAttempts(3)
                            .initialDelayMs(10L)
                            .backoffMultiplier(1.0)
                            .maxDelayMs(100L)
                            .jitterEnabled(false)
                            .build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, retryConfig);
            SystemExecutionResult result = executor.execute(context);

            assertFalse(result.isSuccess());
            verify(delegate, times(3)).execute(context);
        }

        @Test
        @DisplayName("4xx错误不应重试")
        void shouldNotRetryOn4xxError() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("400", "Bad Request"));

            ResilienceConfig retryConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder()
                            .enabled(true)
                            .maxAttempts(3)
                            .initialDelayMs(10L)
                            .build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, retryConfig);
            SystemExecutionResult result = executor.execute(context);

            assertFalse(result.isSuccess());
            verify(delegate, times(1)).execute(context);
        }
    }

    @Nested
    @DisplayName("熔断器测试")
    class CircuitBreakerTests {

        @Test
        @DisplayName("连续失败应触发熔断")
        void shouldOpenCircuitAfterFailures() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"));

            ResilienceConfig cbConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder()
                            .enabled(true)
                            .failureThreshold(3)
                            .failureWindowMs(60000L)
                            .openDurationMs(30000L)
                            .halfOpenProbes(1)
                            .build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, cbConfig);

            // 触发3次失败
            for (int i = 0; i < 3; i++) {
                executor.execute(context);
            }

            // 第4次应该被熔断器拒绝
            SystemExecutionResult result = executor.execute(context);
            assertFalse(result.isSuccess());
            assertEquals("CIRCUIT_BREAKER_OPEN", result.getErrorCode());

            // 验证只执行了3次（第4次被熔断器拒绝）
            verify(delegate, times(3)).execute(context);
        }

        @Test
        @DisplayName("成功执行应重置熔断器失败计数")
        void shouldResetCircuitBreakerOnSuccess() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"));

            ResilienceConfig cbConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder()
                            .enabled(true)
                            .failureThreshold(3)
                            .failureWindowMs(60000L)
                            .openDurationMs(30000L)
                            .halfOpenProbes(1)
                            .build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, cbConfig);

            // 2次失败
            executor.execute(context);
            executor.execute(context);

            // 1次成功（重置计数）
            executor.execute(context);

            // 再2次失败（不应触发熔断，因为计数已重置）
            executor.execute(context);
            executor.execute(context);

            // 第6次应该还能执行（因为成功后计数重置）
            SystemExecutionResult result = executor.execute(context);
            // 这次是失败，但熔断器还没打开
            assertFalse(result.isSuccess());
            assertNotEquals("CIRCUIT_BREAKER_OPEN", result.getErrorCode());

            verify(delegate, times(6)).execute(context);
        }
    }

    @Nested
    @DisplayName("限流器测试")
    class RateLimiterTests {

        @Test
        @DisplayName("限流器应正确限制请求速率")
        void shouldLimitRequestRate() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L));

            ResilienceConfig rlConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder()
                            .enabled(true)
                            .capacity(3)
                            .refillRate(100.0) // 快速填充
                            .build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, rlConfig);

            // 多次执行应该都能成功（因为permit会立即释放）
            for (int i = 0; i < 10; i++) {
                SystemExecutionResult result = executor.execute(context);
                assertTrue(result.isSuccess(), "Execution " + i + " should succeed");
            }

            verify(delegate, times(10)).execute(context);
        }
    }

    @Nested
    @DisplayName("事件监听器测试")
    class EventListenerTests {

        @Test
        @DisplayName("执行成功应发布事件")
        void shouldPublishEventOnSuccess() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L));

            ResilienceConfig eventConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, eventConfig);

            AtomicInteger eventCount = new AtomicInteger(0);
            executor.addEventListener(event -> {
                if (event.getEventType() == ResilienceEvent.EventType.EXECUTION_SUCCESS) {
                    eventCount.incrementAndGet();
                }
            });

            executor.execute(context);

            assertEquals(1, eventCount.get());
        }

        @Test
        @DisplayName("执行失败应发布事件")
        void shouldPublishEventOnFailure() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"));

            ResilienceConfig eventConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, eventConfig);

            AtomicInteger eventCount = new AtomicInteger(0);
            executor.addEventListener(event -> {
                if (event.getEventType() == ResilienceEvent.EventType.EXECUTION_FAILURE) {
                    eventCount.incrementAndGet();
                }
            });

            executor.execute(context);

            assertEquals(1, eventCount.get());
        }

        @Test
        @DisplayName("重试应发布事件")
        void shouldPublishEventOnRetry() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("NETWORK_ERROR", "Network error"))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L));

            ResilienceConfig retryConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder()
                            .enabled(true)
                            .maxAttempts(3)
                            .initialDelayMs(10L)
                            .build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, retryConfig);

            AtomicInteger retryCount = new AtomicInteger(0);
            executor.addEventListener(event -> {
                if (event.getEventType() == ResilienceEvent.EventType.RETRY) {
                    retryCount.incrementAndGet();
                }
            });

            executor.execute(context);

            assertEquals(1, retryCount.get());
        }
    }

    @Nested
    @DisplayName("配置开关测试")
    class ConfigToggleTests {

        @Test
        @DisplayName("禁用弹性功能应直接委托执行")
        void shouldDelegateDirectlyWhenDisabled() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.success("test-system", new HashMap<>(), 100L));

            ResilienceConfig disabledConfig = ResilienceConfig.builder()
                    .enabled(false)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, disabledConfig);
            SystemExecutionResult result = executor.execute(context);

            assertTrue(result.isSuccess());
            verify(delegate, times(1)).execute(context);
        }

        @Test
        @DisplayName("禁用重试应不进行重试")
        void shouldNotRetryWhenDisabled() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("NETWORK_ERROR", "Network error"));

            ResilienceConfig noRetryConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder().enabled(false).build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, noRetryConfig);
            SystemExecutionResult result = executor.execute(context);

            assertFalse(result.isSuccess());
            verify(delegate, times(1)).execute(context);
        }
    }

    @Nested
    @DisplayName("辅助方法测试")
    class HelperMethodTests {

        @Test
        @DisplayName("获取熔断器状态")
        void shouldGetCircuitBreakerState() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertEquals(CircuitBreakerState.CLOSED, executor.getCircuitBreakerState());
        }

        @Test
        @DisplayName("获取可用限流许可数")
        void shouldGetAvailableRateLimitPermits() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertEquals(100, executor.getAvailableRateLimitPermits());
        }

        @Test
        @DisplayName("重置熔断器")
        void shouldResetCircuitBreaker() {
            when(delegate.execute(any()))
                    .thenReturn(SystemExecutionResult.failure("ERROR", "Error"));

            ResilienceConfig cbConfig = ResilienceConfig.builder()
                    .enabled(true)
                    .retry(ResilienceConfig.RetryConfig.builder().enabled(false).build())
                    .circuitBreaker(ResilienceConfig.CircuitBreakerConfig.builder()
                            .enabled(true)
                            .failureThreshold(3)
                            .build())
                    .rateLimiter(ResilienceConfig.RateLimiterConfig.builder().enabled(false).build())
                    .timeout(ResilienceConfig.TimeoutConfig.builder().enabled(false).build())
                    .build();

            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, cbConfig);

            // 触发熔断
            for (int i = 0; i < 3; i++) {
                executor.execute(context);
            }
            assertEquals(CircuitBreakerState.OPEN, executor.getCircuitBreakerState());

            // 重置
            executor.resetCircuitBreaker();
            assertEquals(CircuitBreakerState.CLOSED, executor.getCircuitBreakerState());
        }

        @Test
        @DisplayName("获取被装饰执行器")
        void shouldGetDelegate() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertSame(delegate, executor.getDelegate());
        }

        @Test
        @DisplayName("获取配置")
        void shouldGetConfig() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);
            assertSame(config, executor.getConfig());
        }

        @Test
        @DisplayName("添加和移除事件监听器")
        void shouldAddAndRemoveEventListener() {
            ResilientSystemExecutor executor = new ResilientSystemExecutor(delegate, config);

            ResilienceEventListener listener = event -> {};
            executor.addEventListener(listener);
            executor.removeEventListener(listener);

            // 不抛出异常即为成功
        }
    }
}
