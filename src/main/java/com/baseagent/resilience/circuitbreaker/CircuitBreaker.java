package com.baseagent.resilience.circuitbreaker;

/**
 * 熔断器接口
 * 提供熔断保护功能
 */
public interface CircuitBreaker {

    /**
     * 判断是否允许执行
     * @return 是否允许执行
     */
    boolean allowExecution();

    /**
     * 记录成功执行
     */
    void recordSuccess();

    /**
     * 记录失败执行
     */
    void recordFailure();

    /**
     * 获取当前状态
     * @return 熔断器状态
     */
    CircuitBreakerState getState();

    /**
     * 获取系统ID
     * @return 系统ID
     */
    String getSystemId();

    /**
     * 重置熔断器
     */
    void reset();

    /**
     * 获取失败次数
     * @return 失败次数
     */
    int getFailureCount();

    /**
     * 获取成功次数
     * @return 成功次数
     */
    int getSuccessCount();
}
