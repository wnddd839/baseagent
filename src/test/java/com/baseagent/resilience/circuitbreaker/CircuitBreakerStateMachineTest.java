package com.baseagent.resilience.circuitbreaker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 熔断器状态机测试
 */
class CircuitBreakerStateMachineTest {

    private CircuitBreakerStateMachine circuitBreaker;

    @BeforeEach
    void setUp() {
        circuitBreaker = new CircuitBreakerStateMachine("test-system");
    }

    @Nested
    @DisplayName("初始状态测试")
    class InitialStateTests {

        @Test
        @DisplayName("初始状态应为CLOSED")
        void shouldBeClosedInitially() {
            assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        }

        @Test
        @DisplayName("初始状态下应允许执行")
        void shouldAllowExecutionInitially() {
            assertTrue(circuitBreaker.allowExecution());
        }

        @Test
        @DisplayName("初始失败次数应为0")
        void shouldHaveZeroFailureCountInitially() {
            assertEquals(0, circuitBreaker.getFailureCount());
        }

        @Test
        @DisplayName("初始成功次数应为0")
        void shouldHaveZeroSuccessCountInitially() {
            assertEquals(0, circuitBreaker.getSuccessCount());
        }
    }

    @Nested
    @DisplayName("CLOSED状态测试")
    class ClosedStateTests {

        @Test
        @DisplayName("记录成功不应改变状态")
        void shouldStayClosedOnSuccess() {
            circuitBreaker.recordSuccess();
            assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        }

        @Test
        @DisplayName("失败次数未达到阈值时应保持CLOSED")
        void shouldStayClosedWhenBelowThreshold() {
            // 默认阈值是5
            for (int i = 0; i < 4; i++) {
                circuitBreaker.recordFailure();
            }
            assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        }

        @Test
        @DisplayName("失败次数达到阈值时应转换到OPEN")
        void shouldTransitionToOpenWhenThresholdReached() {
            // 默认阈值是5
            for (int i = 0; i < 5; i++) {
                circuitBreaker.recordFailure();
            }
            assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());
        }

        @Test
        @DisplayName("成功后应重置失败计数")
        void shouldResetFailureCountOnSuccess() {
            circuitBreaker.recordFailure();
            circuitBreaker.recordFailure();
            circuitBreaker.recordSuccess();
            assertEquals(0, circuitBreaker.getFailureCount());
        }
    }

    @Nested
    @DisplayName("OPEN状态测试")
    class OpenStateTests {

        @BeforeEach
        void setUp() {
            // 触发熔断
            for (int i = 0; i < 5; i++) {
                circuitBreaker.recordFailure();
            }
            assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());
        }

        @Test
        @DisplayName("OPEN状态下不应允许执行")
        void shouldNotAllowExecutionWhenOpen() {
            assertFalse(circuitBreaker.allowExecution());
        }

        @Test
        @DisplayName("OPEN状态在恢复时间后应转换到HALF_OPEN")
        void shouldTransitionToHalfOpenAfterRecoveryTime() throws InterruptedException {
            // 使用短恢复时间的熔断器
            CircuitBreakerStateMachine shortRecoveryCB = CircuitBreakerStateMachine.builder("test")
                    .openDurationMs(100L)
                    .build();

            // 触发熔断
            for (int i = 0; i < 5; i++) {
                shortRecoveryCB.recordFailure();
            }
            assertEquals(CircuitBreakerState.OPEN, shortRecoveryCB.getState());

            // 等待恢复时间
            Thread.sleep(150);

            // 应该允许执行（转换到HALF_OPEN）
            assertTrue(shortRecoveryCB.allowExecution());
            assertEquals(CircuitBreakerState.HALF_OPEN, shortRecoveryCB.getState());
        }
    }

    @Nested
    @DisplayName("HALF_OPEN状态测试")
    class HalfOpenStateTests {

        @BeforeEach
        void setUp() throws InterruptedException {
            // 使用短恢复时间的熔断器
            circuitBreaker = CircuitBreakerStateMachine.builder("test")
                    .failureThreshold(3)
                    .openDurationMs(100L)
                    .halfOpenProbes(2)
                    .build();

            // 触发熔断
            for (int i = 0; i < 3; i++) {
                circuitBreaker.recordFailure();
            }
            assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());

            // 等待恢复时间
            Thread.sleep(150);

            // 转换到HALF_OPEN
            circuitBreaker.allowExecution();
            assertEquals(CircuitBreakerState.HALF_OPEN, circuitBreaker.getState());
        }

        @Test
        @DisplayName("HALF_OPEN状态下应允许探测请求")
        void shouldAllowProbeRequests() {
            assertTrue(circuitBreaker.allowExecution());
        }

        @Test
        @DisplayName("探测成功后应转换到CLOSED")
        void shouldTransitionToClosedOnProbeSuccess() {
            circuitBreaker.recordSuccess();
            assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
        }

        @Test
        @DisplayName("探测失败后应回到OPEN")
        void shouldTransitionBackToOpenOnProbeFailure() {
            circuitBreaker.recordFailure();
            assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());
        }

        @Test
        @DisplayName("超过探测次数后不应允许执行")
        void shouldNotAllowExecutionAfterProbesExhausted() {
            // 默认配置是1次探测
            CircuitBreakerStateMachine singleProbeCB = CircuitBreakerStateMachine.builder("test")
                    .failureThreshold(3)
                    .openDurationMs(100L)
                    .halfOpenProbes(1)
                    .build();

            // 触发熔断并等待恢复
            for (int i = 0; i < 3; i++) {
                singleProbeCB.recordFailure();
            }
            try {
                Thread.sleep(150);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            // 第一次探测应该成功
            assertTrue(singleProbeCB.allowExecution());
            assertEquals(CircuitBreakerState.HALF_OPEN, singleProbeCB.getState());

            // 第二次探测应该失败
            assertFalse(singleProbeCB.allowExecution());
        }
    }

    @Nested
    @DisplayName("重置测试")
    class ResetTests {

        @Test
        @DisplayName("重置后应恢复到初始状态")
        void shouldResetToInitialState() {
            // 触发熔断
            for (int i = 0; i < 5; i++) {
                circuitBreaker.recordFailure();
            }
            assertEquals(CircuitBreakerState.OPEN, circuitBreaker.getState());

            // 重置
            circuitBreaker.reset();

            assertEquals(CircuitBreakerState.CLOSED, circuitBreaker.getState());
            assertEquals(0, circuitBreaker.getFailureCount());
            assertEquals(0, circuitBreaker.getSuccessCount());
            assertTrue(circuitBreaker.allowExecution());
        }
    }

    @Nested
    @DisplayName("自定义配置测试")
    class CustomConfigTests {

        @Test
        @DisplayName("自定义失败阈值")
        void shouldUseCustomFailureThreshold() {
            CircuitBreakerStateMachine customCB = CircuitBreakerStateMachine.builder("test")
                    .failureThreshold(10)
                    .build();

            // 9次失败不应触发熔断
            for (int i = 0; i < 9; i++) {
                customCB.recordFailure();
            }
            assertEquals(CircuitBreakerState.CLOSED, customCB.getState());

            // 第10次失败应触发熔断
            customCB.recordFailure();
            assertEquals(CircuitBreakerState.OPEN, customCB.getState());
        }

        @Test
        @DisplayName("自定义半开探测次数")
        void shouldUseCustomHalfOpenProbes() throws InterruptedException {
            CircuitBreakerStateMachine customCB = CircuitBreakerStateMachine.builder("test")
                    .failureThreshold(3)
                    .openDurationMs(100L)
                    .halfOpenProbes(3)
                    .build();

            // 触发熔断
            for (int i = 0; i < 3; i++) {
                customCB.recordFailure();
            }

            // 等待恢复
            Thread.sleep(150);

            // 应该允许3次探测
            assertTrue(customCB.allowExecution());
            assertTrue(customCB.allowExecution());
            assertTrue(customCB.allowExecution());
            assertFalse(customCB.allowExecution());
        }
    }

    @Nested
    @DisplayName("状态枚举测试")
    class StateEnumTests {

        @Test
        @DisplayName("CLOSED状态应允许执行")
        void closedShouldAllowExecution() {
            assertTrue(CircuitBreakerState.CLOSED.allowsExecution());
        }

        @Test
        @DisplayName("OPEN状态不应允许执行")
        void openShouldNotAllowExecution() {
            assertFalse(CircuitBreakerState.OPEN.allowsExecution());
        }

        @Test
        @DisplayName("HALF_OPEN状态应允许执行")
        void halfOpenShouldAllowExecution() {
            assertTrue(CircuitBreakerState.HALF_OPEN.allowsExecution());
        }

        @Test
        @DisplayName("状态应有描述")
        void statesShouldHaveDescriptions() {
            assertNotNull(CircuitBreakerState.CLOSED.getDescription());
            assertNotNull(CircuitBreakerState.OPEN.getDescription());
            assertNotNull(CircuitBreakerState.HALF_OPEN.getDescription());
        }
    }
}
