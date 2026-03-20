package com.baseagent.exception;

/**
 * 审批相关异常
 */
public class ApprovalException extends BaseAgentException {
    public ApprovalException(String message) {
        super("APPROVAL_ERROR", "Approval failed", message);
    }

    public ApprovalException(String message, String userMessage) {
        super("APPROVAL_ERROR", userMessage, message);
    }
}
