package com.baseagent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * System 执行结果
 * 封装执行结果和元数据
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemExecutionResult {

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 错误码
     */
    private String errorCode;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 执行结果数据
     */
    private Map<String, Object> data;

    /**
     * 执行耗时（毫秒）
     */
    private Long durationMs;

    /**
     * System ID
     */
    private String systemId;

    /**
     * 执行时间戳
     */
    private Long timestamp;

    /**
     * 创建成功结果
     */
    public static SystemExecutionResult success(String systemId, Map<String, Object> data, Long durationMs) {
        return SystemExecutionResult.builder()
                .success(true)
                .systemId(systemId)
                .data(data)
                .durationMs(durationMs)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 创建失败结果
     */
    public static SystemExecutionResult failure(String errorCode, String errorMessage) {
        return SystemExecutionResult.builder()
                .success(false)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .timestamp(System.currentTimeMillis())
                .build();
    }
}
