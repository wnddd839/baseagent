package com.baseagent.resilience.ratelimiter;

/**
 * 限流器接口
 * 提供流量控制功能
 */
public interface RateLimiter {

    /**
     * 尝试获取许可
     * @return 是否获取成功
     */
    boolean tryAcquire();

    /**
     * 尝试获取指定数量的许可
     * @param permits 许可数量
     * @return 是否获取成功
     */
    boolean tryAcquire(int permits);

    /**
     * 释放许可
     */
    void release();

    /**
     * 释放指定数量的许可
     * @param permits 许可数量
     */
    void release(int permits);

    /**
     * 获取可用许可数
     * @return 可用许可数
     */
    int getAvailablePermits();

    /**
     * 获取系统ID
     * @return 系统ID
     */
    String getSystemId();

    /**
     * 获取桶容量
     * @return 桶容量
     */
    int getCapacity();

    /**
     * 获取填充速率（每秒）
     * @return 填充速率
     */
    double getRefillRate();
}
