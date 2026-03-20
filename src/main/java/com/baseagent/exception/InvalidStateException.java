package com.baseagent.exception;

/**
 * 无效状态异常
 */
public class InvalidStateException extends BaseAgentException {
    public InvalidStateException(String message) {
        super("INVALID_STATE", "Operation not allowed in current state", message);
    }

    public InvalidStateException(String message, String userMessage) {
        super("INVALID_STATE", userMessage, message);
    }
}
