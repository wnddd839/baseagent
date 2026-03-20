package com.baseagent.resilience.retry;

import java.util.ArrayList;
import java.util.List;

/**
 * 重试上下文
 * 记录重试过程中的状态信息
 */
public class RetryContext {

    /**
     * 当前重试次数（从0开始）
     */
    private int attemptCount;

    /**
     * 最大重试次数
     */
    private final int maxAttempts;

    /**
     * 异常历史
     */
    private final List<Exception> exceptionHistory;

    /**
     * 开始时间
     */
    private final long startTime;

    /**
     * 上次重试时间
     */
    private long lastRetryTime;

    /**
     * 创建重试上下文
     * @param maxAttempts 最大重试次数
     */
    public RetryContext(int maxAttempts) {
        this.maxAttempts = maxAttempts;
        this.attemptCount = 0;
        this.exceptionHistory = new ArrayList<>();
        this.startTime = System.currentTimeMillis();
        this.lastRetryTime = startTime;
    }

    /**
     * 记录一次尝试
     * @param exception 异常（可为null）
     */
    public void recordAttempt(Exception exception) {
        attemptCount++;
        lastRetryTime = System.currentTimeMillis();
        if (exception != null) {
            exceptionHistory.add(exception);
        }
    }

    /**
     * 是否还有重试机会
     * @return 是否可以重试
     */
    public boolean canRetry() {
        return attemptCount < maxAttempts;
    }

    /**
     * 获取当前重试次数
     * @return 重试次数
     */
    public int getAttemptCount() {
        return attemptCount;
    }

    /**
     * 获取最大重试次数
     * @return 最大重试次数
     */
    public int getMaxAttempts() {
        return maxAttempts;
    }

    /**
     * 获取异常历史
     * @return 异常列表
     */
    public List<Exception> getExceptionHistory() {
        return new ArrayList<>(exceptionHistory);
    }

    /**
     * 获取最后一次异常
     * @return 最后一次异常，如果没有则返回null
     */
    public Exception getLastException() {
        if (exceptionHistory.isEmpty()) {
            return null;
        }
        return exceptionHistory.get(exceptionHistory.size() - 1);
    }

    /**
     * 获取总耗时（毫秒）
     * @return 总耗时
     */
    public long getTotalDurationMs() {
        return System.currentTimeMillis() - startTime;
    }

    /**
     * 获取上次重试后的耗时（毫秒）
     * @return 上次重试后的耗时
     */
    public long getTimeSinceLastRetryMs() {
        return System.currentTimeMillis() - lastRetryTime;
    }

    /**
     * 重置上下文
     */
    public void reset() {
        attemptCount = 0;
        exceptionHistory.clear();
    }

    @Override
    public String toString() {
        return String.format("RetryContext{attempt=%d/%d, exceptions=%d, duration=%dms}",
                attemptCount, maxAttempts, exceptionHistory.size(), getTotalDurationMs());
    }
}
