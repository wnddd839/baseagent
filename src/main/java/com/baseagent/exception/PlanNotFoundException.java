package com.baseagent.exception;

/**
 * 执行计划未找到异常
 */
public class PlanNotFoundException extends BaseAgentException {
    public PlanNotFoundException(String planId) {
        super("PLAN_NOT_FOUND", "Execution plan not found", "Plan not found: " + planId);
    }
}
