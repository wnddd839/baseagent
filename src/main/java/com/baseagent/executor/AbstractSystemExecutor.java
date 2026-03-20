package com.baseagent.executor;

import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * System 执行器抽象基类
 * 提供通用的执行器功能
 */
@Slf4j
public abstract class AbstractSystemExecutor implements SystemExecutor {

    /**
     * 默认超时时间（秒）
     */
    protected static final int DEFAULT_TIMEOUT_SECONDS = 30;

    /**
     * 默认重试次数
     */
    protected static final int DEFAULT_MAX_RETRIES = 3;

    @Override
    public boolean supports(String systemId) {
        SystemManifest manifest = getManifest();
        return manifest != null && systemId != null && !systemId.isEmpty() && systemId.equals(manifest.getId());
    }

    @Override
    public String validateInput(Map<String, Object> input) {
        if (input == null) {
            return "Input cannot be null";
        }

        SystemManifest manifest = getManifest();
        if (manifest == null || manifest.getInputSchema() == null) {
            return null;
        }

        // 基本验证：检查必需字段
        Map<String, Object> inputSchema = manifest.getInputSchema();
        if (inputSchema.containsKey("required")) {
            Object requiredFields = inputSchema.get("required");
            if (requiredFields instanceof java.util.List) {
                @SuppressWarnings("unchecked")
                java.util.List<String> required = (java.util.List<String>) requiredFields;
                for (String field : required) {
                    if (!input.containsKey(field) || input.get(field) == null) {
                        return "Required field missing: " + field;
                    }
                }
            }
        }

        return null;
    }

    /**
     * 执行前的准备操作
     * @param context 执行上下文
     */
    protected void preExecute(SystemExecutionContext context) {
        log.debug("Preparing execution for system: {}", getManifest().getId());
    }

    /**
     * 执行后的清理操作
     * @param context 执行上下文
     * @param result 执行结果
     */
    protected void postExecute(SystemExecutionContext context, SystemExecutionResult result) {
        log.debug("Completed execution for system: {}, success: {}",
                  getManifest().getId(), result.isSuccess());
    }

    /**
     * 处理执行异常
     * @param context 执行上下文
     * @param e 异常
     * @return 处理后的结果
     */
    protected SystemExecutionResult handleException(SystemExecutionContext context, Exception e) {
        log.error("Execution failed for system: {}, error: {}",
                  getManifest().getId(), e.getMessage(), e);
        return SystemExecutionResult.failure("EXECUTION_ERROR", e.getMessage());
    }
}
