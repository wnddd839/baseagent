package com.baseagent.resilience.circuitbreaker;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 熔断器状态机实现
 * 支持三种状态：CLOSED, OPEN, HALF_OPEN
 */
@Slf4j
public class CircuitBreakerStateMachine implements CircuitBreaker {

    /**
     * 默认失败阈值
     */
    public static final int DEFAULT_FAILURE_THRESHOLD = 5;

    /**
     * 默认失败窗口（毫秒）
     */
    public static final long DEFAULT_FAILURE_WINDOW_MS = 60000L;

    /**
     * 默认打开持续时间（毫秒）
     */
    public static final long DEFAULT_OPEN_DURATION_MS = 30000L;

    /**
     * 默认半开探测次数
     */
    public static final int DEFAULT_HALF_OPEN_PROBES = 1;

    private final String systemId;
    private final int failureThreshold;
    private final long failureWindowMs;
    private final long openDurationMs;
    private final int halfOpenProbes;

    private final AtomicReference<CircuitBreakerState> state;
    private final AtomicInteger failureCount;
    private final AtomicInteger successCount;
    private final AtomicInteger halfOpenProbeCount;
    private final AtomicLong lastFailureTime;
    private final AtomicLong stateChangeTime;

    /**
     * 使用默认配置创建
     * @param systemId 系统ID
     */
    public CircuitBreakerStateMachine(String systemId) {
        this(systemId, DEFAULT_FAILURE_THRESHOLD, DEFAULT_FAILURE_WINDOW_MS,
             DEFAULT_OPEN_DURATION_MS, DEFAULT_HALF_OPEN_PROBES);
    }

    /**
     * 使用自定义配置创建
     * @param systemId 系统ID
     * @param failureThreshold 失败阈值
     * @param failureWindowMs 失败窗口（毫秒）
     * @param openDurationMs 打开持续时间（毫秒）
     * @param halfOpenProbes 半开探测次数
     */
    public CircuitBreakerStateMachine(String systemId, int failureThreshold,
                                       long failureWindowMs, long openDurationMs,
                                       int halfOpenProbes) {
        this.systemId = systemId;
        this.failureThreshold = failureThreshold;
        this.failureWindowMs = failureWindowMs;
        this.openDurationMs = openDurationMs;
        this.halfOpenProbes = halfOpenProbes;

        this.state = new AtomicReference<>(CircuitBreakerState.CLOSED);
        this.failureCount = new AtomicInteger(0);
        this.successCount = new AtomicInteger(0);
        this.halfOpenProbeCount = new AtomicInteger(0);
        this.lastFailureTime = new AtomicLong(0);
        this.stateChangeTime = new AtomicLong(System.currentTimeMillis());
    }

    @Override
    public boolean allowExecution() {
        CircuitBreakerState currentState = state.get();

        switch (currentState) {
            case CLOSED:
                return true;

            case OPEN:
                // 检查是否应该转换到半开状态
                if (shouldTransitionToHalfOpen()) {
                    transitionTo(CircuitBreakerState.HALF_OPEN);
                    return allowExecution();
                }
                return false;

            case HALF_OPEN:
                // 检查探测次数
                int probes = halfOpenProbeCount.incrementAndGet();
                if (probes <= halfOpenProbes) {
                    log.debug("Circuit breaker [{}] allowing probe request {}/{}",
                            systemId, probes, halfOpenProbes);
                    return true;
                }
                return false;

            default:
                return false;
        }
    }

    @Override
    public void recordSuccess() {
        successCount.incrementAndGet();

        CircuitBreakerState currentState = state.get();
        if (currentState == CircuitBreakerState.HALF_OPEN) {
            // 半开状态下成功，转换到关闭状态
            log.info("Circuit breaker [{}] received success in HALF_OPEN state, transitioning to CLOSED",
                    systemId);
            transitionTo(CircuitBreakerState.CLOSED);
        } else if (currentState == CircuitBreakerState.CLOSED) {
            // 关闭状态下成功，重置失败计数
            failureCount.set(0);
        }
    }

    @Override
    public void recordFailure() {
        failureCount.incrementAndGet();
        lastFailureTime.set(System.currentTimeMillis());

        CircuitBreakerState currentState = state.get();

        if (currentState == CircuitBreakerState.CLOSED) {
            // 检查是否超过失败阈值
            if (failureCount.get() >= failureThreshold) {
                log.warn("Circuit breaker [{}] failure threshold reached ({}), transitioning to OPEN",
                        systemId, failureThreshold);
                transitionTo(CircuitBreakerState.OPEN);
            }
        } else if (currentState == CircuitBreakerState.HALF_OPEN) {
            // 半开状态下失败，回到打开状态
            log.warn("Circuit breaker [{}] received failure in HALF_OPEN state, transitioning back to OPEN",
                    systemId);
            transitionTo(CircuitBreakerState.OPEN);
        }
    }

    @Override
    public CircuitBreakerState getState() {
        return state.get();
    }

    @Override
    public String getSystemId() {
        return systemId;
    }

    @Override
    public void reset() {
        state.set(CircuitBreakerState.CLOSED);
        failureCount.set(0);
        successCount.set(0);
        halfOpenProbeCount.set(0);
        lastFailureTime.set(0);
        stateChangeTime.set(System.currentTimeMillis());
        log.info("Circuit breaker [{}] has been reset", systemId);
    }

    @Override
    public int getFailureCount() {
        return failureCount.get();
    }

    @Override
    public int getSuccessCount() {
        return successCount.get();
    }

    /**
     * 检查是否应该转换到半开状态
     */
    private boolean shouldTransitionToHalfOpen() {
        long now = System.currentTimeMillis();
        long openTime = stateChangeTime.get();
        return (now - openTime) >= openDurationMs;
    }

    /**
     * 转换到新状态
     * @param newState 新状态
     */
    private void transitionTo(CircuitBreakerState newState) {
        CircuitBreakerState oldState = state.getAndSet(newState);
        stateChangeTime.set(System.currentTimeMillis());

        if (newState == CircuitBreakerState.CLOSED) {
            // 重置计数器
            failureCount.set(0);
            halfOpenProbeCount.set(0);
        } else if (newState == CircuitBreakerState.HALF_OPEN) {
            // 重置探测计数
            halfOpenProbeCount.set(0);
        }

        if (oldState != newState) {
            log.info("Circuit breaker [{}] state changed: {} -> {}",
                    systemId, oldState, newState);
        }
    }

    /**
     * Builder 构建器
     */
    public static Builder builder(String systemId) {
        return new Builder(systemId);
    }

    public static class Builder {
        private final String systemId;
        private int failureThreshold = DEFAULT_FAILURE_THRESHOLD;
        private long failureWindowMs = DEFAULT_FAILURE_WINDOW_MS;
        private long openDurationMs = DEFAULT_OPEN_DURATION_MS;
        private int halfOpenProbes = DEFAULT_HALF_OPEN_PROBES;

        public Builder(String systemId) {
            this.systemId = systemId;
        }

        public Builder failureThreshold(int failureThreshold) {
            this.failureThreshold = failureThreshold;
            return this;
        }

        public Builder failureWindowMs(long failureWindowMs) {
            this.failureWindowMs = failureWindowMs;
            return this;
        }

        public Builder openDurationMs(long openDurationMs) {
            this.openDurationMs = openDurationMs;
            return this;
        }

        public Builder halfOpenProbes(int halfOpenProbes) {
            this.halfOpenProbes = halfOpenProbes;
            return this;
        }

        public CircuitBreakerStateMachine build() {
            return new CircuitBreakerStateMachine(systemId, failureThreshold,
                    failureWindowMs, openDurationMs, halfOpenProbes);
        }
    }
}
