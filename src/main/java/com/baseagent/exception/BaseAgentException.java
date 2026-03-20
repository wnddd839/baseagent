package com.baseagent.exception;

import lombok.Getter;

/**
 * 基础异常类
 * 分离内部错误消息和用户友好消息，防止信息泄露
 */
@Getter
public class BaseAgentException extends RuntimeException {
    private final String errorCode;
    private final String userMessage;

    public BaseAgentException(String errorCode, String userMessage, String internalMessage) {
        super(internalMessage);
        this.errorCode = errorCode;
        this.userMessage = userMessage;
    }

    public BaseAgentException(String errorCode, String userMessage) {
        this(errorCode, userMessage, userMessage);
    }
}
