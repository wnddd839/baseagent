package com.baseagent.resilience.timeout;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeoutException;

/**
 * 超时管理器接口
 * 提供超时控制功能
 */
public interface TimeoutManager {

    /**
     * 执行带超时的任务
     * @param task 任务
     * @param timeoutMs 超时时间（毫秒）
     * @param <T> 返回类型
     * @return 任务结果
     * @throws TimeoutException 超时异常
     * @throws Exception 其他异常
     */
    <T> T executeWithTimeout(Callable<T> task, long timeoutMs) throws TimeoutException, Exception;

    /**
     * 设置超时时间
     * @param timeoutMs 超时时间（毫秒）
     */
    void setTimeout(long timeoutMs);

    /**
     * 获取超时时间
     * @return 超时时间（毫秒）
     */
    long getTimeout();

    /**
     * 获取系统ID
     * @return 系统ID
     */
    String getSystemId();
}
