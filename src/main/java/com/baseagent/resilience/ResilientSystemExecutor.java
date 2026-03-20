package com.baseagent.resilience;

import com.baseagent.executor.SystemExecutor;
import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import com.baseagent.resilience.circuitbreaker.CircuitBreaker;
import com.baseagent.resilience.circuitbreaker.CircuitBreakerState;
import com.baseagent.resilience.circuitbreaker.CircuitBreakerStateMachine;
import com.baseagent.resilience.config.ResilienceConfig;
import com.baseagent.resilience.event.ResilienceEvent;
import com.baseagent.resilience.event.ResilienceEventListener;
import com.baseagent.resilience.ratelimiter.RateLimiter;
import com.baseagent.resilience.ratelimiter.TokenBucketRateLimiter;
import com.baseagent.resilience.retry.ExponentialBackoffRetryPolicy;
import com.baseagent.resilience.retry.RetryContext;
import com.baseagent.resilience.retry.RetryPolicy;
import com.baseagent.resilience.timeout.DefaultTimeoutManager;
import com.baseagent.resilience.timeout.TimeoutManager;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeoutException;

/**
 * 弹性系统执行器
 * 装饰现有的 SystemExecutor，组合重试、熔断、限流、超时功能
 */
@Slf4j
public class ResilientSystemExecutor implements SystemExecutor {

    /**
     * 被装饰的执行器
     */
    private final SystemExecutor delegate;

    /**
     * 弹性配置
     */
    private final ResilienceConfig config;

    /**
     * 重试策略
     */
    private final RetryPolicy retryPolicy;

    /**
     * 熔断器
     */
    private final CircuitBreaker circuitBreaker;

    /**
     * 限流器
     */
    private final RateLimiter rateLimiter;

    /**
     * 超时管理器
     */
    private final TimeoutManager timeoutManager;

    /**
     * 事件监听器列表
     */
    private final List<ResilienceEventListener> eventListeners;

    /**
     * 创建弹性执行器
     * @param delegate 被装饰的执行器
     * @param config 弹性配置
     */
    public ResilientSystemExecutor(SystemExecutor delegate, ResilienceConfig config) {
        this.delegate = delegate;
        this.config = config;
        this.eventListeners = new ArrayList<>();

        String systemId = getSystemId();

        // 初始化重试策略
        if (config.getRetry() != null && config.getRetry().isEnabled()) {
            ResilienceConfig.RetryConfig retryConfig = config.getRetry();
            this.retryPolicy = ExponentialBackoffRetryPolicy.builder()
                    .initialDelayMs(retryConfig.getInitialDelayMs())
                    .backoffMultiplier(retryConfig.getBackoffMultiplier())
                    .maxDelayMs(retryConfig.getMaxDelayMs())
                    .maxAttempts(retryConfig.getMaxAttempts())
                    .jitterEnabled(retryConfig.isJitterEnabled())
                    .jitterRatio(retryConfig.getJitterRatio())
                    .build();
        } else {
            this.retryPolicy = null;
        }

        // 初始化熔断器
        if (config.getCircuitBreaker() != null && config.getCircuitBreaker().isEnabled()) {
            ResilienceConfig.CircuitBreakerConfig cbConfig = config.getCircuitBreaker();
            this.circuitBreaker = CircuitBreakerStateMachine.builder(systemId)
                    .failureThreshold(cbConfig.getFailureThreshold())
                    .failureWindowMs(cbConfig.getFailureWindowMs())
                    .openDurationMs(cbConfig.getOpenDurationMs())
                    .halfOpenProbes(cbConfig.getHalfOpenProbes())
                    .build();
        } else {
            this.circuitBreaker = null;
        }

        // 初始化限流器
        if (config.getRateLimiter() != null && config.getRateLimiter().isEnabled()) {
            ResilienceConfig.RateLimiterConfig rlConfig = config.getRateLimiter();
            this.rateLimiter = TokenBucketRateLimiter.builder(systemId)
                    .capacity(rlConfig.getCapacity())
                    .refillRate(rlConfig.getRefillRate())
                    .build();
        } else {
            this.rateLimiter = null;
        }

        // 初始化超时管理器
        if (config.getTimeout() != null && config.getTimeout().isEnabled()) {
            ResilienceConfig.TimeoutConfig timeoutConfig = config.getTimeout();
            this.timeoutManager = DefaultTimeoutManager.builder(systemId)
                    .timeoutMs(timeoutConfig.getTimeoutMs())
                    .build();
        } else {
            this.timeoutManager = null;
        }

        log.info("ResilientSystemExecutor created for system [{}] with config: retry={}, circuitBreaker={}, rateLimiter={}, timeout={}",
                systemId,
                retryPolicy != null,
                circuitBreaker != null,
                rateLimiter != null,
                timeoutManager != null);
    }

    @Override
    public SystemExecutionResult execute(SystemExecutionContext context) {
        String systemId = getSystemId();
        long startTime = System.currentTimeMillis();

        // 检查熔断器
        if (circuitBreaker != null && !circuitBreaker.allowExecution()) {
            log.warn("Circuit breaker is OPEN for system [{}], rejecting request", systemId);
            publishEvent(ResilienceEvent.circuitBreakerStateChange(systemId,
                    CircuitBreakerState.OPEN.name(), CircuitBreakerState.OPEN.name()));
            return SystemExecutionResult.failure("CIRCUIT_BREAKER_OPEN",
                    "Circuit breaker is open for system: " + systemId);
        }

        // 检查限流器
        if (rateLimiter != null && !rateLimiter.tryAcquire()) {
            log.warn("Rate limit exceeded for system [{}], available permits: {}",
                    systemId, rateLimiter.getAvailablePermits());
            publishEvent(ResilienceEvent.rateLimited(systemId, rateLimiter.getAvailablePermits()));
            return SystemExecutionResult.failure("RATE_LIMITED",
                    "Rate limit exceeded for system: " + systemId);
        }

        try {
            // 执行带重试的逻辑
            SystemExecutionResult result = executeWithRetry(context);

            // 记录执行结果
            long durationMs = System.currentTimeMillis() - startTime;
            if (result.isSuccess()) {
                if (circuitBreaker != null) {
                    circuitBreaker.recordSuccess();
                }
                publishEvent(ResilienceEvent.executionSuccess(systemId, durationMs));
            } else {
                if (circuitBreaker != null) {
                    circuitBreaker.recordFailure();
                }
                publishEvent(ResilienceEvent.executionFailure(systemId,
                        result.getErrorCode(), result.getErrorMessage()));
            }

            return result;
        } finally {
            // 释放限流器许可
            if (rateLimiter != null) {
                rateLimiter.release();
            }
        }
    }

    /**
     * 带重试的执行
     */
    private SystemExecutionResult executeWithRetry(SystemExecutionContext context) {
        String systemId = getSystemId();
        // 【修复NPE】明确检查 retryPolicy
        int maxAttempts = (retryPolicy != null) ? retryPolicy.getMaxAttempts() : 1;
        RetryContext retryContext = new RetryContext(maxAttempts);

        while (true) {
            try {
                // 执行带超时的任务
                SystemExecutionResult result;
                if (timeoutManager != null) {
                    long timeoutMs = context.getTimeoutSeconds() != null ?
                            context.getTimeoutSeconds() * 1000L : timeoutManager.getTimeout();
                    result = timeoutManager.executeWithTimeout(() -> delegate.execute(context), timeoutMs);
                } else {
                    result = delegate.execute(context);
                }

                // 检查是否需要重试（基于错误码）
                if (!result.isSuccess() && shouldRetryForErrorCode(result)) {
                    // 创建一个 IOException 以便重试策略可以识别
                    Exception retryException = new IOException(
                            String.format("[%s] %s", result.getErrorCode(), result.getErrorMessage()));
                    retryContext.recordAttempt(retryException);

                    if (retryPolicy != null && retryPolicy.shouldRetry(retryContext.getAttemptCount(), retryException)) {
                        long delay = retryPolicy.getDelayMillis(retryContext.getAttemptCount());
                        log.info("Retrying system [{}] after {}ms, attempt {}/{}",
                                systemId, delay, retryContext.getAttemptCount(), retryPolicy.getMaxAttempts());
                        publishEvent(ResilienceEvent.retry(systemId,
                                retryContext.getAttemptCount(), retryPolicy.getMaxAttempts(), retryException));
                        sleep(delay);
                        continue;
                    }
                }

                return result;

            } catch (TimeoutException e) {
                log.warn("Execution timed out for system [{}]", systemId);
                publishEvent(ResilienceEvent.timeout(systemId,
                        timeoutManager != null ? timeoutManager.getTimeout() : 0));
                retryContext.recordAttempt(e);

                if (retryPolicy != null && retryPolicy.shouldRetry(retryContext.getAttemptCount(), e)) {
                    long delay = retryPolicy.getDelayMillis(retryContext.getAttemptCount());
                    log.info("Retrying system [{}] after timeout, attempt {}/{}",
                            systemId, retryContext.getAttemptCount(), retryPolicy.getMaxAttempts());
                    publishEvent(ResilienceEvent.retry(systemId,
                            retryContext.getAttemptCount(), retryPolicy.getMaxAttempts(), e));
                    sleep(delay);
                    continue;
                }

                return SystemExecutionResult.failure("TIMEOUT", "Execution timed out");

            } catch (Exception e) {
                log.error("Execution failed for system [{}]: {}", systemId, e.getMessage(), e);
                retryContext.recordAttempt(e);

                if (retryPolicy != null && retryPolicy.shouldRetry(retryContext.getAttemptCount(), e)) {
                    long delay = retryPolicy.getDelayMillis(retryContext.getAttemptCount());
                    log.info("Retrying system [{}] after error, attempt {}/{}",
                            systemId, retryContext.getAttemptCount(), retryPolicy.getMaxAttempts());
                    publishEvent(ResilienceEvent.retry(systemId,
                            retryContext.getAttemptCount(), retryPolicy.getMaxAttempts(), e));
                    sleep(delay);
                    continue;
                }

                return SystemExecutionResult.failure("EXECUTION_ERROR", e.getMessage());
            }
        }
    }

    /**
     * 判断是否应该基于错误码重试
     */
    private boolean shouldRetryForErrorCode(SystemExecutionResult result) {
        if (result.getErrorCode() == null) {
            return false;
        }

        // 5xx 错误应该重试
        String errorCode = result.getErrorCode();
        if (errorCode.startsWith("5") || errorCode.contains("5xx")) {
            return true;
        }

        // 429 限流错误应该重试
        if ("429".equals(errorCode) || errorCode.contains("RATE_LIMIT")) {
            return true;
        }

        // 网络相关错误应该重试
        if (errorCode.contains("NETWORK") || errorCode.contains("CONNECTION") ||
            errorCode.contains("TIMEOUT") || errorCode.contains("IO")) {
            return true;
        }

        return false;
    }

    /**
     * 睡眠指定时间
     */
    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 获取系统ID
     */
    private String getSystemId() {
        SystemManifest manifest = delegate.getManifest();
        return manifest != null ? manifest.getId() : "unknown";
    }

    @Override
    public boolean supports(String systemId) {
        return delegate.supports(systemId);
    }

    @Override
    public SystemManifest getManifest() {
        return delegate.getManifest();
    }

    @Override
    public String validateInput(Map<String, Object> input) {
        return delegate.validateInput(input);
    }

    @Override
    public int getPriority() {
        return delegate.getPriority();
    }

    /**
     * 添加事件监听器
     * @param listener 事件监听器
     */
    public void addEventListener(ResilienceEventListener listener) {
        if (listener != null) {
            eventListeners.add(listener);
        }
    }

    /**
     * 移除事件监听器
     * @param listener 事件监听器
     */
    public void removeEventListener(ResilienceEventListener listener) {
        eventListeners.remove(listener);
    }

    /**
     * 发布事件
     * @param event 弹性事件
     */
    private void publishEvent(ResilienceEvent event) {
        for (ResilienceEventListener listener : eventListeners) {
            try {
                listener.onEvent(event);
            } catch (Exception e) {
                log.error("Error publishing event to listener: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * 获取熔断器状态
     * @return 熔断器状态
     */
    public CircuitBreakerState getCircuitBreakerState() {
        return circuitBreaker != null ? circuitBreaker.getState() : null;
    }

    /**
     * 获取可用限流许可数
     * @return 可用许可数
     */
    public int getAvailableRateLimitPermits() {
        return rateLimiter != null ? rateLimiter.getAvailablePermits() : -1;
    }

    /**
     * 重置熔断器
     */
    public void resetCircuitBreaker() {
        if (circuitBreaker != null) {
            circuitBreaker.reset();
        }
    }

    /**
     * 获取被装饰的执行器
     * @return 被装饰的执行器
     */
    public SystemExecutor getDelegate() {
        return delegate;
    }

    /**
     * 获取弹性配置
     * @return 弹性配置
     */
    public ResilienceConfig getConfig() {
        return config;
    }
}
