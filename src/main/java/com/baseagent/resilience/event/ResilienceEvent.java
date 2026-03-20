package com.baseagent.resilience.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 弹性事件
 * 记录弹性组件的状态变化和操作
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResilienceEvent {

    /**
     * 事件类型枚举
     */
    public enum EventType {
        /**
         * 重试事件
         */
        RETRY,

        /**
         * 熔断器状态变化事件
         */
        CIRCUIT_BREAKER_STATE_CHANGE,

        /**
         * 限流事件
         */
        RATE_LIMITED,

        /**
         * 超时事件
         */
        TIMEOUT,

        /**
         * 执行成功事件
         */
        EXECUTION_SUCCESS,

        /**
         * 执行失败事件
         */
        EXECUTION_FAILURE
    }

    /**
     * 事件ID
     */
    private String eventId;

    /**
     * 事件类型
     */
    private EventType eventType;

    /**
     * 系统ID
     */
    private String systemId;

    /**
     * 时间戳
     */
    private Instant timestamp;

    /**
     * 事件详情
     */
    private String details;

    /**
     * 额外数据
     */
    private Map<String, Object> metadata;

    /**
     * 创建重试事件
     * @param systemId 系统ID
     * @param attempt 重试次数
     * @param maxAttempts 最大重试次数
     * @param exception 异常
     * @return 重试事件
     */
    public static ResilienceEvent retry(String systemId, int attempt, int maxAttempts, Exception exception) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.RETRY)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Retry attempt %d/%d: %s", attempt, maxAttempts,
                        exception != null ? exception.getMessage() : "unknown"))
                .build();
    }

    /**
     * 创建熔断器状态变化事件
     * @param systemId 系统ID
     * @param oldState 旧状态
     * @param newState 新状态
     * @return 熔断器状态变化事件
     */
    public static ResilienceEvent circuitBreakerStateChange(String systemId, String oldState, String newState) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.CIRCUIT_BREAKER_STATE_CHANGE)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Circuit breaker state changed: %s -> %s", oldState, newState))
                .build();
    }

    /**
     * 创建限流事件
     * @param systemId 系统ID
     * @param availablePermits 可用许可数
     * @return 限流事件
     */
    public static ResilienceEvent rateLimited(String systemId, int availablePermits) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.RATE_LIMITED)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Rate limited, available permits: %d", availablePermits))
                .build();
    }

    /**
     * 创建超时事件
     * @param systemId 系统ID
     * @param timeoutMs 超时时间（毫秒）
     * @return 超时事件
     */
    public static ResilienceEvent timeout(String systemId, long timeoutMs) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.TIMEOUT)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Execution timed out after %dms", timeoutMs))
                .build();
    }

    /**
     * 创建执行成功事件
     * @param systemId 系统ID
     * @param durationMs 执行耗时（毫秒）
     * @return 执行成功事件
     */
    public static ResilienceEvent executionSuccess(String systemId, long durationMs) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.EXECUTION_SUCCESS)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Execution succeeded in %dms", durationMs))
                .build();
    }

    /**
     * 创建执行失败事件
     * @param systemId 系统ID
     * @param errorCode 错误码
     * @param errorMessage 错误信息
     * @return 执行失败事件
     */
    public static ResilienceEvent executionFailure(String systemId, String errorCode, String errorMessage) {
        return ResilienceEvent.builder()
                .eventId(generateEventId())
                .eventType(EventType.EXECUTION_FAILURE)
                .systemId(systemId)
                .timestamp(Instant.now())
                .details(String.format("Execution failed: [%s] %s", errorCode, errorMessage))
                .build();
    }

    /**
     * 生成事件ID
     * @return 事件ID
     */
    private static String generateEventId() {
        return "evt-" + System.currentTimeMillis() + "-" + ThreadLocalRandom.current().nextInt(10000);
    }
}
