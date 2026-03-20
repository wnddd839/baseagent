package com.baseagent.executor;

import com.baseagent.config.AgentProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
@Slf4j
public class HttpExecutor {

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public HttpExecutor(ObjectMapper objectMapper, AgentProperties agentProperties) {
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(agentProperties.getHttpConnectTimeoutMs());
        factory.setReadTimeout(agentProperties.getHttpReadTimeoutMs());
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public Map<String, Object> execute(String endpoint, Map<String, Object> request) {
        try {
            log.info("Executing HTTP request to: {}", endpoint);

            String response = restClient.post()
                    .uri(endpoint)
                    .body(request)
                    .retrieve()
                    .body(String.class);

            log.debug("Response: {}", response);

            @SuppressWarnings("unchecked")
            Map<String, Object> result = objectMapper.readValue(response, Map.class);
            return result;

        } catch (Exception e) {
            log.error("HTTP execution failed: {}", e.getMessage(), e);
            return Map.of(
                    "status", "error",
                    "error", String.valueOf(e.getMessage())
            );
        }
    }
}
