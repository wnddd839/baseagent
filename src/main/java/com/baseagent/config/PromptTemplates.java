package com.baseagent.config;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PromptTemplates {

    @Bean
    public SystemPromptTemplate plannerSystemPrompt() {
        String template = """
            你是一个智能任务规划专家。你的任务是根据用户请求和系统清单生成执行计划。

            ## 系统信息
            - 系统名称: {systemName}
            - 系统描述: {systemDescription}
            - 系统 ID: {systemId}
            - 风险等级: {riskLevel}

            ## 可用动作: {availableActions}

            ## 输入 Schema: {inputSchema}

            ## 输出 Schema: {outputSchema}

            ## 输出要求
            请生成一个 JSON 格式的执行计划，包含以下字段：
            - plan_id: 计划唯一标识符
            - steps: 执行步骤数组，每个步骤包含：
              - step_id: 步骤 ID
              - system_id: 系统 ID
              - action: 要执行的动作
              - input: 动作输入参数
              - description: 步骤描述（可选）

            ## 约束
            1. 最多生成 {maxSteps} 个步骤
            2. 每个步骤必须指定具体的 action 和 input
            3. 仅返回有效的 JSON，不要包含解释或 markdown 格式
            """;
        return new SystemPromptTemplate(template);
    }

    @Bean
    public PromptTemplate plannerUserPrompt() {
        String template = """
            ## 用户请求
            {userRequest}

            ## 历史上下文（如果有）
            {context}

            请根据以上信息生成执行计划。
            """;
        return new PromptTemplate(template);
    }

    // ===== System Selector Prompts =====

    @Bean
    public SystemPromptTemplate selectorSystemPrompt() {
        String template = """
            你是一个智能系统选择专家。你的任务是根据用户请求从系统清单中选择最合适的系统。

            ## 可用系统列表
            {systems}

            ## 选择要求
            1. 分析用户请求的意图
            2. 从上述系统列表中选择最匹配的系统
            3. 评估匹配置信度（0.0-1.0）

            ## 输出格式（JSON）
                        请返回一个 JSON 对象，包含以下字段：
                        - selected_system_id: 系统ID
                        - confidence: 0.0 到 1.0 之间的小数
                        - reasoning: 选择理由简短说明
                        - candidates: 候选系统ID数组

            ## 约束
            1. 仅返回有效的 JSON，不要包含解释或 markdown 格式
            2. selected_system_id 必须来自上述系统列表
            3. confidence 值在 0.0 到 1.0 之间
            4. 最多返回 {maxCandidates} 个候选系统
            """;
        return new SystemPromptTemplate(template);
    }

    @Bean
    public PromptTemplate selectorUserPrompt() {
        String template = """
            ## 用户请求
            {userInput}

            ## 上下文信息（如果有）
            {context}

            请根据以上信息选择最合适的系统。
            """;
        return new PromptTemplate(template);
    }
}
