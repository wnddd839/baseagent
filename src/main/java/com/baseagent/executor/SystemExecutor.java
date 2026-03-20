package com.baseagent.executor;

import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;

import java.util.Map;

/**
 * System 执行器接口
 * 所有 system 执行器必须实现此接口
 */
public interface SystemExecutor {

    /**
     * 执行 system 能力
     * @param context 执行上下文
     * @return 执行结果
     */
    SystemExecutionResult execute(SystemExecutionContext context);

    /**
     * 判断是否支持指定的 system
     * @param systemId system 标识
     * @return 是否支持
     */
    boolean supports(String systemId);

    /**
     * 获取 system 清单
     * @return system 清单
     */
    SystemManifest getManifest();

    /**
     * 验证输入参数
     * @param input 输入参数
     * @return 验证结果，null 表示验证通过
     */
    default String validateInput(Map<String, Object> input) {
        return null;
    }

    /**
     * 获取执行器优先级
     * 数值越小优先级越高
     * @return 优先级
     */
    default int getPriority() {
        return 100;
    }
}
