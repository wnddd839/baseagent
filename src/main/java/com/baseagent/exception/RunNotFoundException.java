package com.baseagent.exception;

/**
 * 运行记录未找到异常
 */
public class RunNotFoundException extends BaseAgentException {
    public RunNotFoundException(String runId) {
        super("RUN_NOT_FOUND", "Run not found", "Run not found: " + runId);
    }
}
