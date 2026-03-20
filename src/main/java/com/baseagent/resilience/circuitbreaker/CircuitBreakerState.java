package com.baseagent.resilience.circuitbreaker;

/**
 * 熔断器状态枚举
 */
public enum CircuitBreakerState {

    /**
     * 关闭状态：正常工作，允许所有请求通过
     */
    CLOSED,

    /**
     * 打开状态：熔断触发，拒绝所有请求
     */
    OPEN,

    /**
     * 半开状态：允许少量请求通过，用于探测服务是否恢复
     */
    HALF_OPEN;

    /**
     * 判断是否允许执行
     * @return 是否允许执行
     */
    public boolean allowsExecution() {
        return this != OPEN;
    }

    /**
     * 获取状态描述
     * @return 状态描述
     */
    public String getDescription() {
        switch (this) {
            case CLOSED:
                return "Circuit is closed, all requests are allowed";
            case OPEN:
                return "Circuit is open, all requests are blocked";
            case HALF_OPEN:
                return "Circuit is half-open, limited requests are allowed for probing";
            default:
                return "Unknown state";
        }
    }
}
