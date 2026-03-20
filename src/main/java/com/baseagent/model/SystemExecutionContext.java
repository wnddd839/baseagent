package com.baseagent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * System 执行上下文
 * 包含执行所需的全部上下文信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemExecutionContext {

    /**
     * 执行 ID
     */
    private String executionId;

    /**
     * System ID
     */
    private String systemId;

    /**
     * 输入参数
     */
    private Map<String, Object> input;

    /**
     * 额外配置
     */
    private Map<String, Object> config;

    /**
     * 执行超时时间（秒）
     */
    private Integer timeoutSeconds;

    /**
     * 最大重试次数
     */
    private Integer maxRetries;

    /**
     * 执行用户
     */
    private String userId;

    /**
     * 会话 ID
     */
    private String sessionId;
}
