package com.baseagent.resilience.ratelimiter;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 令牌桶限流器实现
 * 支持突发流量
 */
@Slf4j
public class TokenBucketRateLimiter implements RateLimiter {

    /**
     * 默认桶容量
     */
    public static final int DEFAULT_CAPACITY = 100;

    /**
     * 默认填充速率（每秒）
     */
    public static final double DEFAULT_REFILL_RATE = 100.0;

    private final String systemId;
    private final int capacity;
    private final double refillRate;
    private final long refillIntervalNanos;

    private final AtomicInteger availablePermits;
    private final AtomicLong lastRefillTime;

    /**
     * 使用默认配置创建
     * @param systemId 系统ID
     */
    public TokenBucketRateLimiter(String systemId) {
        this(systemId, DEFAULT_CAPACITY, DEFAULT_REFILL_RATE);
    }

    /**
     * 使用自定义配置创建
     * @param systemId 系统ID
     * @param capacity 桶容量
     * @param refillRate 填充速率（每秒）
     */
    public TokenBucketRateLimiter(String systemId, int capacity, double refillRate) {
        this.systemId = systemId;
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.refillIntervalNanos = (long) (1_000_000_000L / refillRate);

        this.availablePermits = new AtomicInteger(capacity);
        this.lastRefillTime = new AtomicLong(System.nanoTime());
    }

    @Override
    public boolean tryAcquire() {
        return tryAcquire(1);
    }

    @Override
    public boolean tryAcquire(int permits) {
        if (permits <= 0) {
            return true;
        }

        // 先补充令牌
        refill();

        // 尝试获取许可
        while (true) {
            int current = availablePermits.get();
            if (current < permits) {
                log.debug("Rate limiter [{}] insufficient permits: {}/{}",
                        systemId, current, permits);
                return false;
            }
            if (availablePermits.compareAndSet(current, current - permits)) {
                return true;
            }
        }
    }

    @Override
    public void release() {
        release(1);
    }

    @Override
    public void release(int permits) {
        if (permits <= 0) {
            return;
        }

        while (true) {
            int current = availablePermits.get();
            int newValue = Math.min(current + permits, capacity);
            if (availablePermits.compareAndSet(current, newValue)) {
                break;
            }
        }
    }

    @Override
    public int getAvailablePermits() {
        refill();
        return availablePermits.get();
    }

    @Override
    public String getSystemId() {
        return systemId;
    }

    @Override
    public int getCapacity() {
        return capacity;
    }

    @Override
    public double getRefillRate() {
        return refillRate;
    }

    /**
     * 补充令牌
     */
    private void refill() {
        long now = System.nanoTime();
        long lastRefill = lastRefillTime.get();

        long elapsed = now - lastRefill;
        if (elapsed < refillIntervalNanos) {
            return;
        }

        // 计算应该添加的令牌数
        long intervals = elapsed / refillIntervalNanos;
        if (intervals <= 0) {
            return;
        }

        // 原子更新
        if (lastRefillTime.compareAndSet(lastRefill, lastRefill + intervals * refillIntervalNanos)) {
            int tokensToAdd = (int) intervals;
            while (true) {
                int current = availablePermits.get();
                int newValue = Math.min(current + tokensToAdd, capacity);
                if (availablePermits.compareAndSet(current, newValue)) {
                    break;
                }
            }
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
        private int capacity = DEFAULT_CAPACITY;
        private double refillRate = DEFAULT_REFILL_RATE;

        public Builder(String systemId) {
            this.systemId = systemId;
        }

        public Builder capacity(int capacity) {
            this.capacity = capacity;
            return this;
        }

        public Builder refillRate(double refillRate) {
            this.refillRate = refillRate;
            return this;
        }

        public TokenBucketRateLimiter build() {
            return new TokenBucketRateLimiter(systemId, capacity, refillRate);
        }
    }
}
