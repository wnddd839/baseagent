package com.example.executor;

import com.baseagent.executor.*;
import com.baseagent.model.*;

import java.util.List;
import java.util.Map;

/**
 * 自定义执行器模板
 *
 * 使用方法：
 * 1. 复制此类到你的项目中
 * 2. 修改类名和实现逻辑
 * 3. 注册到 SystemExecutorRegistry
 *
 * 主要类参考：
 * - SystemExecutor: com.baseagent.executor.SystemExecutor
 * - AbstractSystemExecutor: com.baseagent.executor.AbstractSystemExecutor
 * - SystemManifest: com.baseagent.model.SystemManifest
 * - SystemExecutionContext: com.baseagent.model.SystemExecutionContext
 * - SystemExecutionResult: com.baseagent.model.SystemExecutionResult
 */
public class CustomExecutorTemplate extends AbstractSystemExecutor {

    // 构造函数
    public CustomExecutorTemplate() {
        super();
    }

    @Override
    public SystemManifest getManifest() {
        return SystemManifest.builder()
                .id("custom_system")                    // 唯一标识符
                .name("Custom System")                  // 显示名称
                .description("系统描述")                // 详细描述
                .mode(SystemManifest.MODE_HTTP)         // 运行模式：HTTP 或 JSON_FILE
                .endpoint("http://localhost:8080/api/execute") // 端点（如果是HTTP模式）
                .riskLevel(SystemManifest.RISK_LOW)     // 风险等级：low, medium, high
                .outputReviewRequired(false)            // 是否需要输出审阅
                .timeoutSeconds(30)                    // 超时时间（秒）
                .inputSchema(createInputSchema())      // 输入 schema
                .outputSchema(createOutputSchema())     // 输出 schema
                .build();
    }

    @Override
    public SystemExecutionResult execute(SystemExecutionContext context) {
        long startTime = System.currentTimeMillis();

        // 1. 预执行检查
        preExecute(context);

        // 2. 获取输入参数（使用 getInput() 方法）
        Map<String, Object> inputs = context.getInput();

        // 3. 验证输入
        String validationError = validateInput(inputs);
        if (validationError != null) {
            return SystemExecutionResult.failure("VALIDATION_ERROR", validationError);
        }

        try {
            // 4. 执行业务逻辑
            Object result = doExecute(inputs);

            // 5. 返回成功结果
            long executionTime = System.currentTimeMillis() - startTime;

            // 注意：success 方法签名是 success(systemId, data, durationMs)
            return SystemExecutionResult.success(
                    getManifest().getId(),
                    (Map<String, Object>) result,
                    executionTime
            );

        } catch (Exception e) {
            // 6. 错误处理
            return handleException(context, e);
        }
    }

    /**
     * 执行核心业务逻辑
     *
     * @param inputs 输入参数
     * @return 执行结果
     */
    private Object doExecute(Map<String, Object> inputs) {
        // TODO: 实现你的业务逻辑
        // 示例：
        // String param1 = (String) inputs.get("param1");
        // Integer param2 = (Integer) inputs.get("param2");

        // 返回结果（必须是 Map 类型）
        return Map.of(
                "status", "success",
                "message", "Operation completed"
        );
    }

    /**
     * 创建输入 schema
     * 用于描述输入参数的结构
     *
     * @return 输入 schema
     */
    private Map<String, Object> createInputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "param1", Map.of(
                                "type", "string",
                                "description", "参数1描述",
                                "example", "example value"
                        ),
                        "param2", Map.of(
                                "type", "integer",
                                "description", "参数2描述",
                                "example", 100
                        ),
                        "optionalParam", Map.of(
                                "type", "string",
                                "description", "可选参数"
                        )
                ),
                "required", List.of("param1")  // 必需参数列表
        );
    }

    /**
     * 创建输出 schema
     * 用于描述输出结果的结构
     *
     * @return 输出 schema
     */
    private Map<String, Object> createOutputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "status", Map.of(
                                "type", "string",
                                "description", "执行状态"
                        ),
                        "message", Map.of(
                                "type", "string",
                                "description", "结果消息"
                        ),
                        "data", Map.of(
                                "type", "object",
                                "description", "返回数据"
                        )
                )
        );
    }

    /**
     * 可选：自定义输入验证
     * 如果需要更复杂的验证逻辑，可以覆盖此方法
     *
     * @param input 输入参数
     * @return 验证错误信息，null 表示验证通过
     */
    @Override
    public String validateInput(Map<String, Object> input) {
        // 调用父类的基本验证
        String parentValidation = super.validateInput(input);
        if (parentValidation != null) {
            return parentValidation;
        }

        // TODO: 添加自定义验证逻辑
        // 示例：
        // String param1 = (String) input.get("param1");
        // if (param1 != null && param1.length() > 100) {
        //     return "param1 must be less than 100 characters";
        // }

        return null;
    }

    /**
     * 可选：自定义优先级
     * 数值越小优先级越高
     *
     * @return 优先级
     */
    @Override
    public int getPriority() {
        return 100; // 默认优先级
    }
}
