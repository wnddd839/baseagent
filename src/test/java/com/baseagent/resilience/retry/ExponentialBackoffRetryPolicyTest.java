package com.baseagent.resilience.retry;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 指数退避重试策略测试
 */
class ExponentialBackoffRetryPolicyTest {

    private ExponentialBackoffRetryPolicy policy;

    @BeforeEach
    void setUp() {
        policy = new ExponentialBackoffRetryPolicy();
    }

    @Nested
    @DisplayName("默认配置测试")
    class DefaultConfigTests {

        @Test
        @DisplayName("默认最大重试次数应为3")
        void shouldHaveDefaultMaxAttempts() {
            assertEquals(3, policy.getMaxAttempts());
        }

        @Test
        @DisplayName("默认初始延迟应为1000ms")
        void shouldHaveDefaultInitialDelay() {
            long delay = policy.getDelayMillis(1);
            // 考虑抖动，延迟应该在750-1250ms之间
            assertTrue(delay >= 750 && delay <= 1250,
                    "Delay should be around 1000ms with jitter, but was: " + delay);
        }
    }

    @Nested
    @DisplayName("重试条件测试")
    class RetryConditionTests {

        @Test
        @DisplayName("IOException应该可重试")
        void shouldRetryOnIOException() {
            IOException exception = new IOException("Network error");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("SocketTimeoutException应该可重试")
        void shouldRetryOnSocketTimeoutException() {
            SocketTimeoutException exception = new SocketTimeoutException("Connection timeout");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("TimeoutException应该可重试")
        void shouldRetryOnTimeoutException() {
            TimeoutException exception = new TimeoutException("Request timeout");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("500错误应该可重试")
        void shouldRetryOn500Error() {
            Exception exception = new RuntimeException("HTTP 500 Internal Server Error");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("502错误应该可重试")
        void shouldRetryOn502Error() {
            Exception exception = new RuntimeException("HTTP 502 Bad Gateway");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("503错误应该可重试")
        void shouldRetryOn503Error() {
            Exception exception = new RuntimeException("HTTP 503 Service Unavailable");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("429错误应该可重试")
        void shouldRetryOn429Error() {
            Exception exception = new RuntimeException("HTTP 429 Too Many Requests");
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("IllegalArgumentException不应该重试")
        void shouldNotRetryOnIllegalArgumentException() {
            IllegalArgumentException exception = new IllegalArgumentException("Invalid argument");
            assertFalse(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("达到最大重试次数后不应该重试")
        void shouldNotRetryAfterMaxAttempts() {
            IOException exception = new IOException("Network error");
            assertFalse(policy.shouldRetry(3, exception));
        }

        @Test
        @DisplayName("null异常不应该重试")
        void shouldNotRetryOnNullException() {
            assertFalse(policy.shouldRetry(1, null));
        }
    }

    @Nested
    @DisplayName("退避延迟测试")
    class BackoffDelayTests {

        @Test
        @DisplayName("第1次重试延迟应约为1000ms")
        void shouldHaveCorrectDelayForFirstRetry() {
            long delay = policy.getDelayMillis(1);
            assertTrue(delay >= 750 && delay <= 1250,
                    "First retry delay should be around 1000ms, but was: " + delay);
        }

        @Test
        @DisplayName("第2次重试延迟应约为2000ms")
        void shouldHaveCorrectDelayForSecondRetry() {
            long delay = policy.getDelayMillis(2);
            assertTrue(delay >= 1500 && delay <= 2500,
                    "Second retry delay should be around 2000ms, but was: " + delay);
        }

        @Test
        @DisplayName("第3次重试延迟应约为4000ms")
        void shouldHaveCorrectDelayForThirdRetry() {
            long delay = policy.getDelayMillis(3);
            assertTrue(delay >= 3000 && delay <= 5000,
                    "Third retry delay should be around 4000ms, but was: " + delay);
        }

        @Test
        @DisplayName("延迟不应超过最大值")
        void shouldNotExceedMaxDelay() {
            // 使用高重试次数测试最大延迟
            long delay = policy.getDelayMillis(10);
            // 默认最大延迟30000ms，考虑抖动25%，最大应该是37500ms
            assertTrue(delay <= 37500,
                    "Delay should not exceed max delay with jitter, but was: " + delay);
        }
    }

    @Nested
    @DisplayName("自定义配置测试")
    class CustomConfigTests {

        @Test
        @DisplayName("自定义最大重试次数")
        void shouldUseCustomMaxAttempts() {
            ExponentialBackoffRetryPolicy customPolicy = ExponentialBackoffRetryPolicy.builder()
                    .maxAttempts(5)
                    .build();

            assertEquals(5, customPolicy.getMaxAttempts());
        }

        @Test
        @DisplayName("自定义初始延迟")
        void shouldUseCustomInitialDelay() {
            ExponentialBackoffRetryPolicy customPolicy = ExponentialBackoffRetryPolicy.builder()
                    .initialDelayMs(500L)
                    .jitterEnabled(false)
                    .build();

            assertEquals(500L, customPolicy.getDelayMillis(1));
        }

        @Test
        @DisplayName("自定义退避倍数")
        void shouldUseCustomBackoffMultiplier() {
            ExponentialBackoffRetryPolicy customPolicy = ExponentialBackoffRetryPolicy.builder()
                    .initialDelayMs(1000L)
                    .backoffMultiplier(3.0)
                    .jitterEnabled(false)
                    .build();

            assertEquals(1000L, customPolicy.getDelayMillis(1));
            assertEquals(3000L, customPolicy.getDelayMillis(2));
            assertEquals(9000L, customPolicy.getDelayMillis(3));
        }

        @Test
        @DisplayName("禁用抖动")
        void shouldDisableJitter() {
            ExponentialBackoffRetryPolicy customPolicy = ExponentialBackoffRetryPolicy.builder()
                    .initialDelayMs(1000L)
                    .jitterEnabled(false)
                    .build();

            // 多次获取延迟，应该都相同
            long delay1 = customPolicy.getDelayMillis(1);
            long delay2 = customPolicy.getDelayMillis(1);
            long delay3 = customPolicy.getDelayMillis(1);

            assertEquals(delay1, delay2);
            assertEquals(delay2, delay3);
        }

        @Test
        @DisplayName("自定义最大延迟")
        void shouldUseCustomMaxDelay() {
            ExponentialBackoffRetryPolicy customPolicy = ExponentialBackoffRetryPolicy.builder()
                    .initialDelayMs(1000L)
                    .backoffMultiplier(10.0)
                    .maxDelayMs(5000L)
                    .jitterEnabled(false)
                    .build();

            // 第3次重试应该是 1000 * 10^2 = 100000，但被限制为5000
            assertEquals(5000L, customPolicy.getDelayMillis(3));
        }
    }

    @Nested
    @DisplayName("自定义可重试异常测试")
    class CustomRetryableExceptionTests {

        @Test
        @DisplayName("添加自定义可重试异常")
        void shouldAddCustomRetryableException() {
            policy.addRetryableException(IllegalStateException.class);

            IllegalStateException exception = new IllegalStateException("Custom error");
            assertTrue(policy.shouldRetry(1, exception));
        }
    }

    @Nested
    @DisplayName("嵌套异常测试")
    class NestedExceptionTests {

        @Test
        @DisplayName("嵌套的IOException应该可重试")
        void shouldRetryOnNestedIOException() {
            Exception exception = new RuntimeException("Wrapper", new IOException("Network error"));
            assertTrue(policy.shouldRetry(1, exception));
        }

        @Test
        @DisplayName("嵌套的TimeoutException应该可重试")
        void shouldRetryOnNestedTimeoutException() {
            Exception exception = new RuntimeException("Wrapper", new TimeoutException("Timeout"));
            assertTrue(policy.shouldRetry(1, exception));
        }
    }
}
