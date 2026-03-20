package com.baseagent.resilience.retry;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeoutException;

/**
 * 指数退避重试策略
 * 支持抖动和可配置的重试条件
 */
public class ExponentialBackoffRetryPolicy implements RetryPolicy {

    /**
     * 默认初始延迟（毫秒）
     */
    public static final long DEFAULT_INITIAL_DELAY_MS = 1000L;

    /**
     * 默认退避倍数
     */
    public static final double DEFAULT_BACKOFF_MULTIPLIER = 2.0;

    /**
     * 默认最大延迟（毫秒）
     */
    public static final long DEFAULT_MAX_DELAY_MS = 30000L;

    /**
     * 默认最大重试次数
     */
    public static final int DEFAULT_MAX_ATTEMPTS = 3;

    /**
     * 默认是否启用抖动
     */
    public static final boolean DEFAULT_JITTER_ENABLED = true;

    /**
     * 抖动比例（0.0-1.0）
     */
    public static final double DEFAULT_JITTER_RATIO = 0.25;

    private final long initialDelayMs;
    private final double backoffMultiplier;
    private final long maxDelayMs;
    private final int maxAttempts;
    private final boolean jitterEnabled;
    private final double jitterRatio;
    private final Set<Class<? extends Exception>> retryableExceptions;
    private final Set<Integer> retryableStatusCodes;
    private final Random random;

    /**
     * 使用默认配置创建
     */
    public ExponentialBackoffRetryPolicy() {
        this(DEFAULT_INITIAL_DELAY_MS, DEFAULT_BACKOFF_MULTIPLIER, DEFAULT_MAX_DELAY_MS,
             DEFAULT_MAX_ATTEMPTS, DEFAULT_JITTER_ENABLED, DEFAULT_JITTER_RATIO);
    }

    /**
     * 使用自定义配置创建
     * @param initialDelayMs 初始延迟（毫秒）
     * @param backoffMultiplier 退避倍数
     * @param maxDelayMs 最大延迟（毫秒）
     * @param maxAttempts 最大重试次数
     * @param jitterEnabled 是否启用抖动
     * @param jitterRatio 抖动比例
     */
    public ExponentialBackoffRetryPolicy(long initialDelayMs, double backoffMultiplier,
                                          long maxDelayMs, int maxAttempts,
                                          boolean jitterEnabled, double jitterRatio) {
        this.initialDelayMs = initialDelayMs;
        this.backoffMultiplier = backoffMultiplier;
        this.maxDelayMs = maxDelayMs;
        this.maxAttempts = maxAttempts;
        this.jitterEnabled = jitterEnabled;
        this.jitterRatio = jitterRatio;
        this.random = new Random();

        // 默认可重试异常
        this.retryableExceptions = new HashSet<>();
        this.retryableExceptions.add(IOException.class);
        this.retryableExceptions.add(SocketTimeoutException.class);
        this.retryableExceptions.add(TimeoutException.class);

        // 默认可重试状态码：5xx 和 429
        this.retryableStatusCodes = new HashSet<>();
        this.retryableStatusCodes.add(429); // Too Many Requests
        for (int code = 500; code < 600; code++) {
            this.retryableStatusCodes.add(code);
        }
    }

    /**
     * Builder 模式构建器
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean shouldRetry(int attempt, Exception exception) {
        if (attempt >= maxAttempts) {
            return false;
        }

        // 检查异常类型
        if (isRetryableException(exception)) {
            return true;
        }

        // 检查 HTTP 状态码
        if (isRetryableHttpException(exception)) {
            return true;
        }

        return false;
    }

    @Override
    public long getDelayMillis(int attempt) {
        // 计算指数退避延迟
        long delay = (long) (initialDelayMs * Math.pow(backoffMultiplier, attempt - 1));

        // 限制最大延迟
        delay = Math.min(delay, maxDelayMs);

        // 添加抖动
        if (jitterEnabled) {
            long jitterRange = (long) (delay * jitterRatio);
            long jitter = (long) ((random.nextDouble() * 2 - 1) * jitterRange);
            delay = delay + jitter;
            delay = Math.max(0, delay);
        }

        return delay;
    }

    @Override
    public int getMaxAttempts() {
        return maxAttempts;
    }

    /**
     * 添加可重试异常类型
     * @param exceptionClass 异常类
     */
    public void addRetryableException(Class<? extends Exception> exceptionClass) {
        retryableExceptions.add(exceptionClass);
    }

    /**
     * 添加可重试状态码
     * @param statusCode HTTP 状态码
     */
    public void addRetryableStatusCode(int statusCode) {
        retryableStatusCodes.add(statusCode);
    }

    /**
     * 判断异常是否可重试
     */
    private boolean isRetryableException(Exception exception) {
        if (exception == null) {
            return false;
        }

        Class<?> exceptionClass = exception.getClass();
        for (Class<? extends Exception> retryableClass : retryableExceptions) {
            if (retryableClass.isAssignableFrom(exceptionClass)) {
                return true;
            }
        }

        // 检查 cause
        Throwable cause = exception.getCause();
        if (cause instanceof Exception) {
            return isRetryableException((Exception) cause);
        }

        return false;
    }

    /**
     * 判断 HTTP 异常是否可重试
     */
    private boolean isRetryableHttpException(Exception exception) {
        if (exception == null) {
            return false;
        }
        
        // 检查异常消息中是否包含状态码
        String message = exception.getMessage();
        if (message != null) {
            for (int statusCode : retryableStatusCodes) {
                if (message.contains(String.valueOf(statusCode))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Builder 构建器
     */
    public static class Builder {
        private long initialDelayMs = DEFAULT_INITIAL_DELAY_MS;
        private double backoffMultiplier = DEFAULT_BACKOFF_MULTIPLIER;
        private long maxDelayMs = DEFAULT_MAX_DELAY_MS;
        private int maxAttempts = DEFAULT_MAX_ATTEMPTS;
        private boolean jitterEnabled = DEFAULT_JITTER_ENABLED;
        private double jitterRatio = DEFAULT_JITTER_RATIO;

        public Builder initialDelayMs(long initialDelayMs) {
            this.initialDelayMs = initialDelayMs;
            return this;
        }

        public Builder backoffMultiplier(double backoffMultiplier) {
            this.backoffMultiplier = backoffMultiplier;
            return this;
        }

        public Builder maxDelayMs(long maxDelayMs) {
            this.maxDelayMs = maxDelayMs;
            return this;
        }

        public Builder maxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
            return this;
        }

        public Builder jitterEnabled(boolean jitterEnabled) {
            this.jitterEnabled = jitterEnabled;
            return this;
        }

        public Builder jitterRatio(double jitterRatio) {
            this.jitterRatio = jitterRatio;
            return this;
        }

        public ExponentialBackoffRetryPolicy build() {
            return new ExponentialBackoffRetryPolicy(initialDelayMs, backoffMultiplier,
                    maxDelayMs, maxAttempts, jitterEnabled, jitterRatio);
        }
    }
}
