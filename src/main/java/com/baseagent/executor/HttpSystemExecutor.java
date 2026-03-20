package com.baseagent.executor;

import com.baseagent.config.AgentProperties;
import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

/**
 * HTTP System 执行器适配器
 * 将 HTTP 调用适配到 SystemExecutor 接口
 */
@Component
@Slf4j
public class HttpSystemExecutor extends AbstractSystemExecutor {

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final SystemManifest manifest;

    @Autowired
    public HttpSystemExecutor(ObjectMapper objectMapper, AgentProperties agentProperties) {
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(agentProperties.getHttpConnectTimeoutMs());
        factory.setReadTimeout(agentProperties.getHttpReadTimeoutMs());
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();

        // 创建 HTTP system 清单
        this.manifest = SystemManifest.builder()
                .id("http")
                .name("HTTP Executor")
                .description("Execute HTTP requests to external endpoints")
                .mode(SystemManifest.MODE_HTTP)
                .riskLevel(SystemManifest.RISK_MEDIUM)
                .timeoutSeconds(agentProperties.getHttpReadTimeoutMs() / 1000)
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "endpoint", Map.of("type", "string", "description", "HTTP endpoint URL"),
                                "method", Map.of("type", "string", "description", "HTTP method", "default", "POST"),
                                "headers", Map.of("type", "object", "description", "HTTP headers"),
                                "body", Map.of("type", "object", "description", "Request body")
                        ),
                        "required", java.util.List.of("endpoint")
                ))
                .outputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "status", Map.of("type", "string"),
                                "data", Map.of("type", "object"),
                                "error", Map.of("type", "string")
                        )
                ))
                .build();
    }

    @Override
    public SystemManifest getManifest() {
        return manifest;
    }

    @Override
    public SystemExecutionResult execute(SystemExecutionContext context) {
        long startTime = System.currentTimeMillis();

        // 预执行检查
        preExecute(context);

        // 验证输入
        Map<String, Object> inputs = context.getInput();
        String validationError = validateInput(inputs);
        if (validationError != null) {
            return SystemExecutionResult.failure("VALIDATION_ERROR", validationError);
        }

        // 提取参数
        String endpoint = extractEndpoint(inputs);
        if (endpoint == null || endpoint.isBlank()) {
            return SystemExecutionResult.failure("VALIDATION_ERROR", "Endpoint is required");
        }

        try {
            log.info("Executing HTTP request to: {}", endpoint);

            // 构建请求
            RestClient.RequestBodySpec requestSpec = restClient.post()
                    .uri(endpoint);

            // 添加 headers
            @SuppressWarnings("unchecked")
            Map<String, String> headers = (Map<String, String>) inputs.get("headers");
            if (headers != null && !headers.isEmpty()) {
                requestSpec.headers(httpHeaders -> {
                    headers.forEach(httpHeaders::add);
                });
            }

            // 添加 body（如果存在）
            Object body = inputs.get("body");
            if (body != null) {
                requestSpec.body(body);
            }

            // 执行请求
            String response = requestSpec
                    .retrieve()
                    .body(String.class);

            log.debug("Response: {}", response);

            // 解析响应
            @SuppressWarnings("unchecked")
            Map<String, Object> result = objectMapper.readValue(response, Map.class);

            long executionTime = System.currentTimeMillis() - startTime;

            // 构建成功结果
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("endpoint", endpoint);
            metadata.put("executionTimeMs", executionTime);

            SystemExecutionResult executionResult = SystemExecutionResult.success(
                    manifest.getId(),
                    result,
                    executionTime
            );

            postExecute(context, executionResult);

            return executionResult;

        } catch (Exception e) {
            log.error("HTTP execution failed: {}", e.getMessage(), e);
            return handleException(context, e);
        }
    }

    @Override
    public String validateInput(Map<String, Object> input) {
        // 先调用父类验证
        String parentValidation = super.validateInput(input);
        if (parentValidation != null) {
            return parentValidation;
        }

        if (input == null) {
            return "Input cannot be null";
        }

        // 检查 endpoint
        if (!input.containsKey("endpoint") || input.get("endpoint") == null) {
            return "Endpoint is required";
        }

        return null;
    }

    private String extractEndpoint(Map<String, Object> inputs) {
        if (inputs == null) {
            return null;
        }
        Object endpoint = inputs.get("endpoint");
        return endpoint != null ? endpoint.toString() : null;
    }
}
