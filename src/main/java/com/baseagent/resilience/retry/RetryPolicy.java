package com.baseagent.resilience.retry;

/**
 * 重试策略接口
 * 定义重试的行为和条件
 */
public interface RetryPolicy {

    /**
     * 判断是否应该重试
     * @param attempt 当前重试次数（从1开始）
     * @param exception 异常
     * @return 是否应该重试
     */
    boolean shouldRetry(int attempt, Exception exception);

    /**
     * 获取重试延迟时间（毫秒）
     * @param attempt 当前重试次数（从1开始）
     * @return 延迟时间（毫秒）
     */
    long getDelayMillis(int attempt);

    /**
     * 获取最大重试次数
     * @return 最大重试次数
     */
    int getMaxAttempts();
}
