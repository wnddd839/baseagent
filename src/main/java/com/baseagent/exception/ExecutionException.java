package com.baseagent.exception;

/**
 * 执行相关异常
 */
public class ExecutionException extends BaseAgentException {
    public ExecutionException(String message) {
        super("EXECUTION_ERROR", "Execution failed", message);
    }

    public ExecutionException(String message, String userMessage) {
        super("EXECUTION_ERROR", userMessage, message);
    }
}
