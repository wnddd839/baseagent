package com.baseagent.mcp;

import com.baseagent.config.AgentProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Slf4j
public class HttpJsonRpcMcpClient implements McpClient {

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public HttpJsonRpcMcpClient(ObjectMapper objectMapper, AgentProperties agentProperties) {
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(agentProperties.getHttpConnectTimeoutMs());
        factory.setReadTimeout(agentProperties.getHttpReadTimeoutMs());

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    @Override
    public Map<String, Object> toolsList(String endpoint) {
        return sendJsonRpc(endpoint, "tools/list", Map.of());
    }

    @Override
    public Map<String, Object> toolsCall(String endpoint, String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new HashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments == null ? Map.of() : arguments);
        return sendJsonRpc(endpoint, "tools/call", params);
    }

    private Map<String, Object> sendJsonRpc(String endpoint, String method, Map<String, Object> params) {
        try {
            Map<String, Object> request = new HashMap<>();
            request.put("jsonrpc", "2.0");
            request.put("id", UUID.randomUUID().toString());
            request.put("method", method);
            request.put("params", params == null ? Map.of() : params);

            String response = restClient.post()
                    .uri(endpoint)
                    .body(request)
                    .retrieve()
                    .body(String.class);

            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(response, Map.class);

            if (parsed.containsKey("error")) {
                return Map.of(
                        "status", "error",
                        "error", String.valueOf(parsed.get("error"))
                );
            }

            Object result = parsed.get("result");
            if (result instanceof Map<?, ?> resultMap) {
                Map<String, Object> responseMap = new HashMap<>();
                for (Map.Entry<?, ?> entry : resultMap.entrySet()) {
                    if (entry.getKey() != null) {
                        responseMap.put(String.valueOf(entry.getKey()), entry.getValue());
                    }
                }
                responseMap.putIfAbsent("status", "success");
                return responseMap;
            }

            return Map.of(
                    "status", "success",
                    "result", result
            );

        } catch (Exception e) {
            log.error("MCP JSON-RPC request failed: endpoint={}, method={}, error={}", endpoint, method, e.getMessage(), e);
            return Map.of(
                    "status", "error",
                    "error", String.valueOf(e.getMessage())
            );
        }
    }
}
