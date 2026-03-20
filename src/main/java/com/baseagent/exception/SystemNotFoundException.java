package com.baseagent.exception;

/**
 * 系统未找到异常
 */
public class SystemNotFoundException extends BaseAgentException {
    public SystemNotFoundException(String systemId) {
        super("SYSTEM_NOT_FOUND", "System not found", "System not found: " + systemId);
    }
}
