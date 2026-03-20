package com.baseagent.resilience.ratelimiter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 令牌桶限流器测试
 */
class TokenBucketRateLimiterTest {

    private TokenBucketRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new TokenBucketRateLimiter("test-system");
    }

    @Nested
    @DisplayName("初始状态测试")
    class InitialStateTests {

        @Test
        @DisplayName("初始可用许可数应等于桶容量")
        void shouldHaveFullCapacityInitially() {
            assertEquals(100, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("初始桶容量应为100")
        void shouldHaveDefaultCapacity() {
            assertEquals(100, rateLimiter.getCapacity());
        }

        @Test
        @DisplayName("初始填充速率应为100/秒")
        void shouldHaveDefaultRefillRate() {
            assertEquals(100.0, rateLimiter.getRefillRate());
        }
    }

    @Nested
    @DisplayName("获取许可测试")
    class AcquirePermitsTests {

        @Test
        @DisplayName("获取单个许可应成功")
        void shouldAcquireSinglePermit() {
            assertTrue(rateLimiter.tryAcquire());
            assertEquals(99, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("获取多个许可应成功")
        void shouldAcquireMultiplePermits() {
            assertTrue(rateLimiter.tryAcquire(10));
            assertEquals(90, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("获取0个许可应成功")
        void shouldAcquireZeroPermits() {
            assertTrue(rateLimiter.tryAcquire(0));
            assertEquals(100, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("获取负数许可应成功")
        void shouldAcquireNegativePermits() {
            assertTrue(rateLimiter.tryAcquire(-5));
            assertEquals(100, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("许可不足时应失败")
        void shouldFailWhenInsufficientPermits() {
            // 获取所有许可
            assertTrue(rateLimiter.tryAcquire(100));
            assertEquals(0, rateLimiter.getAvailablePermits());

            // 再次获取应失败
            assertFalse(rateLimiter.tryAcquire());
        }

        @Test
        @DisplayName("获取超过容量的许可应失败")
        void shouldFailWhenExceedingCapacity() {
            assertFalse(rateLimiter.tryAcquire(101));
        }
    }

    @Nested
    @DisplayName("释放许可测试")
    class ReleasePermitsTests {

        @Test
        @DisplayName("释放许可应增加可用许可数")
        void shouldIncreasePermitsOnRelease() {
            rateLimiter.tryAcquire(50);
            assertEquals(50, rateLimiter.getAvailablePermits());

            rateLimiter.release(10);
            assertEquals(60, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("释放许可不应超过桶容量")
        void shouldNotExceedCapacityOnRelease() {
            rateLimiter.release(50);
            assertEquals(100, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("释放0个许可不应改变可用许可数")
        void shouldNotChangePermitsOnZeroRelease() {
            rateLimiter.tryAcquire(50);
            rateLimiter.release(0);
            assertEquals(50, rateLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("释放负数许可不应改变可用许可数")
        void shouldNotChangePermitsOnNegativeRelease() {
            rateLimiter.tryAcquire(50);
            rateLimiter.release(-10);
            assertEquals(50, rateLimiter.getAvailablePermits());
        }
    }

    @Nested
    @DisplayName("令牌补充测试")
    class RefillTests {

        @Test
        @DisplayName("经过一段时间后应补充令牌")
        void shouldRefillTokensOverTime() throws InterruptedException {
            // 获取所有令牌
            rateLimiter.tryAcquire(100);
            assertEquals(0, rateLimiter.getAvailablePermits());

            // 等待一段时间（100ms应该补充约10个令牌）
            Thread.sleep(150);

            // 应该有新的令牌
            int available = rateLimiter.getAvailablePermits();
            assertTrue(available > 0, "Should have refilled tokens, but available: " + available);
        }

        @Test
        @DisplayName("补充令牌不应超过桶容量")
        void shouldNotExceedCapacityOnRefill() throws InterruptedException {
            // 等待一段时间
            Thread.sleep(100);

            // 可用许可数不应超过容量
            assertTrue(rateLimiter.getAvailablePermits() <= 100);
        }
    }

    @Nested
    @DisplayName("自定义配置测试")
    class CustomConfigTests {

        @Test
        @DisplayName("自定义桶容量")
        void shouldUseCustomCapacity() {
            TokenBucketRateLimiter customLimiter = new TokenBucketRateLimiter("test", 50, 100.0);
            assertEquals(50, customLimiter.getCapacity());
            assertEquals(50, customLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("自定义填充速率")
        void shouldUseCustomRefillRate() {
            TokenBucketRateLimiter customLimiter = new TokenBucketRateLimiter("test", 100, 50.0);
            assertEquals(50.0, customLimiter.getRefillRate());
        }

        @Test
        @DisplayName("Builder模式创建")
        void shouldCreateWithBuilder() {
            TokenBucketRateLimiter customLimiter = TokenBucketRateLimiter.builder("test")
                    .capacity(200)
                    .refillRate(200.0)
                    .build();

            assertEquals(200, customLimiter.getCapacity());
            assertEquals(200.0, customLimiter.getRefillRate());
            assertEquals(200, customLimiter.getAvailablePermits());
        }
    }

    @Nested
    @DisplayName("并发测试")
    class ConcurrencyTests {

        @Test
        @DisplayName("并发获取许可应正确处理")
        void shouldHandleConcurrentAcquires() throws InterruptedException {
            TokenBucketRateLimiter concurrentLimiter = new TokenBucketRateLimiter("test", 100, 1000.0);
            int threadCount = 10;
            int acquiresPerThread = 5;
            Thread[] threads = new Thread[threadCount];
            int[] successCounts = new int[threadCount];

            for (int i = 0; i < threadCount; i++) {
                final int index = i;
                threads[i] = new Thread(() -> {
                    for (int j = 0; j < acquiresPerThread; j++) {
                        if (concurrentLimiter.tryAcquire()) {
                            successCounts[index]++;
                        }
                    }
                });
            }

            for (Thread thread : threads) {
                thread.start();
            }

            for (Thread thread : threads) {
                thread.join();
            }

            int totalSuccess = 0;
            for (int count : successCounts) {
                totalSuccess += count;
            }

            // 总成功次数不应超过初始容量
            assertTrue(totalSuccess <= 100,
                    "Total successful acquires should not exceed capacity, but was: " + totalSuccess);
        }
    }

    @Nested
    @DisplayName("边界条件测试")
    class BoundaryConditionTests {

        @Test
        @DisplayName("容量为1的限流器")
        void shouldWorkWithCapacityOfOne() {
            TokenBucketRateLimiter tinyLimiter = new TokenBucketRateLimiter("test", 1, 100.0);
            assertEquals(1, tinyLimiter.getAvailablePermits());

            assertTrue(tinyLimiter.tryAcquire());
            assertEquals(0, tinyLimiter.getAvailablePermits());

            assertFalse(tinyLimiter.tryAcquire());

            tinyLimiter.release();
            assertEquals(1, tinyLimiter.getAvailablePermits());
        }

        @Test
        @DisplayName("填充速率为0的限流器")
        void shouldWorkWithZeroRefillRate() {
            TokenBucketRateLimiter noRefillLimiter = new TokenBucketRateLimiter("test", 100, 0.0);
            assertEquals(100, noRefillLimiter.getAvailablePermits());

            noRefillLimiter.tryAcquire(100);
            assertEquals(0, noRefillLimiter.getAvailablePermits());

            // 等待一段时间，不应补充令牌
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            assertEquals(0, noRefillLimiter.getAvailablePermits());
        }
    }
}
