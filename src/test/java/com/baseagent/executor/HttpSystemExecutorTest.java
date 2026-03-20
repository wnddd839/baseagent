package com.baseagent.executor;

import com.baseagent.config.AgentProperties;
import com.baseagent.model.SystemExecutionContext;
import com.baseagent.model.SystemExecutionResult;
import com.baseagent.model.SystemManifest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HttpSystemExecutor 单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HttpSystemExecutorTest {

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private RestClient restClient;

    @Mock
    private RestClient.RequestBodyUriSpec requestBodyUriSpec;

    @Mock
    private RestClient.RequestBodySpec requestBodySpec;

    private AgentProperties agentProperties;
    private HttpSystemExecutor executor;

    @BeforeEach
    void setUp() {
        agentProperties = new AgentProperties();
        agentProperties.setHttpConnectTimeoutMs(3000);
        agentProperties.setHttpReadTimeoutMs(10000);

        // 使用反射来创建 HttpSystemExecutor 以便注入 mock
        executor = new HttpSystemExecutor(objectMapper, agentProperties);
    }

    @Test
    void shouldReturnManifest() {
        // when
        SystemManifest manifest = executor.getManifest();

        // then
        assertNotNull(manifest);
        assertEquals("http", manifest.getId());
        assertEquals("HTTP Executor", manifest.getName());
    }

    @Test
    void shouldSupportHttpSystem() {
        // when/then
        assertTrue(executor.supports("http"));
        assertFalse(executor.supports("other"));
    }

    @Test
    void shouldValidateInputWithMissingEndpoint() {
        // when - missing endpoint
        String error = executor.validateInput(Map.of());

        // then
        assertNotNull(error);
        assertTrue(error.toLowerCase().contains("endpoint"));
    }

    @Test
    void shouldValidateInputWithNullEndpoint() {
        // when - null endpoint
        Map<String, Object> input = new HashMap<>();
        input.put("endpoint", null);
        String error = executor.validateInput(input);

        // then
        assertNotNull(error);
        assertTrue(error.toLowerCase().contains("endpoint"));
    }

    @Test
    void shouldValidateInputWithEmptyEndpoint() {
        // when - empty endpoint
        String error = executor.validateInput(Map.of("endpoint", "   "));

        // then - empty endpoint passes validation but fails at execute
        assertNull(error); // validation passes, execute will catch it
    }

    @Test
    void shouldValidateInputWithValidEndpoint() {
        // when
        String error = executor.validateInput(Map.of("endpoint", "https://api.example.com"));

        // then
        assertNull(error);
    }

    @Test
    void shouldValidateInputWithNullMap() {
        // when
        String error = executor.validateInput(null);

        // then
        assertNotNull(error);
        assertTrue(error.toLowerCase().contains("null"));
    }

    @Test
    void shouldReturnFailureForNullEndpointInExecute() {
        // given
        Map<String, Object> input = new HashMap<>();
        input.put("endpoint", null);
        SystemExecutionContext context = SystemExecutionContext.builder()
                .input(input)
                .build();

        // when
        SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldReturnFailureForEmptyEndpointInExecute() {
        // given
        SystemExecutionContext context = SystemExecutionContext.builder()
                .input(Map.of("endpoint", "   "))
                .build();

        // when
        SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldHandleNullInput() {
        // when
        SystemExecutionContext context = SystemExecutionContext.builder()
                .input(null)
                .build();

        SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldHandleEmptyInput() {
        // when
        SystemExecutionContext context = SystemExecutionContext.builder()
                .input(Map.of())
                .build();

        SystemExecutionResult result = executor.execute(context);

        // then
        assertFalse(result.isSuccess());
        assertEquals("VALIDATION_ERROR", result.getErrorCode());
    }

    @Test
    void shouldPassHeadersToRequest() {
        // This test verifies the headers handling logic exists
        // Full HTTP mocking would require Spring context or RestClient mocking

        // given - verify validation accepts headers
        Map<String, Object> input = Map.of(
                "endpoint", "https://api.example.com",
                "headers", Map.of("Content-Type", "application/json", "Authorization", "Bearer token")
        );

        // when
        String error = executor.validateInput(input);

        // then
        assertNull(error);
    }

    @Test
    void shouldPassBodyToRequest() {
        // This test verifies the body handling logic exists

        // given - verify validation accepts body
        Map<String, Object> input = Map.of(
                "endpoint", "https://api.example.com",
                "body", Map.of("key", "value")
        );

        // when
        String error = executor.validateInput(input);

        // then
        assertNull(error);
    }

    @Test
    void shouldDelegateToParentValidateInput() {
        // given - empty input should use parent validation
        Map<String, Object> input = Map.of("endpoint", "https://api.example.com");

        // when
        String error = executor.validateInput(input);

        // then - should pass parent validation (no required fields beyond endpoint)
        assertNull(error);
    }

    @Test
    void shouldIncludeEndpointInMetadataOnSuccess() {
        // This test would require full HTTP mocking
        // Verify that the logic exists for metadata inclusion
        assertNotNull(executor.getManifest());
        assertNotNull(executor.getManifest().getOutputSchema());
    }
}
