package com.baseagent.mcp;

import com.baseagent.config.AgentProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("HttpJsonRpcMcpClient Unit Tests")
class HttpJsonRpcMcpClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AgentProperties agentProperties = new AgentProperties();
    private final LinkedBlockingQueue<String> requestBodies = new LinkedBlockingQueue<>();

    private HttpServer server;
    private String endpoint;
    private HttpJsonRpcMcpClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/mcp", exchange -> {
            byte[] requestBytes = exchange.getRequestBody().readAllBytes();
            requestBodies.offer(new String(requestBytes, StandardCharsets.UTF_8));

            String responseJson = "{\"jsonrpc\":\"2.0\",\"id\":\"test\",\"result\":{\"status\":\"success\"}}";
            byte[] responseBytes = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBytes.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(responseBytes);
            }
        });
        server.start();

        endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/mcp";
        client = new HttpJsonRpcMcpClient(objectMapper, agentProperties);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("toolsList should wrap JSON-RPC request with tools/list")
    void toolsList_shouldWrapRequestSuccessfully() throws Exception {
        Map<String, Object> response = client.toolsList(endpoint);

        assertThat(response.get("status")).isEqualTo("success");

        String requestBody = requestBodies.poll(1, TimeUnit.SECONDS);
        assertThat(requestBody).isNotBlank();

        Map<String, Object> request = objectMapper.readValue(requestBody, new TypeReference<>() {});
        assertThat(request.get("jsonrpc")).isEqualTo("2.0");
        assertThat(request.get("method")).isEqualTo("tools/list");
        assertThat(request.get("id")).isNotNull();
        assertThat(request.get("params")).isEqualTo(Map.of());
    }

    @Test
    @DisplayName("toolsCall should wrap JSON-RPC request with tools/call")
    void toolsCall_shouldWrapRequestSuccessfully() throws Exception {
        Map<String, Object> arguments = Map.of("user_input", "hello");

        Map<String, Object> response = client.toolsCall(endpoint, "execute", arguments);

        assertThat(response.get("status")).isEqualTo("success");

        String requestBody = requestBodies.poll(1, TimeUnit.SECONDS);
        assertThat(requestBody).isNotBlank();

        Map<String, Object> request = objectMapper.readValue(requestBody, new TypeReference<>() {});
        assertThat(request.get("jsonrpc")).isEqualTo("2.0");
        assertThat(request.get("method")).isEqualTo("tools/call");
        assertThat(request.get("id")).isNotNull();

        @SuppressWarnings("unchecked")
        Map<String, Object> params = (Map<String, Object>) request.get("params");
        assertThat(params.get("name")).isEqualTo("execute");
        assertThat(params.get("arguments")).isEqualTo(arguments);
    }

    @Test
    @DisplayName("toolsList should return error map when transport fails")
    void toolsList_shouldReturnError_whenTransportFails() {
        Map<String, Object> response = client.toolsList("http://127.0.0.1:1/mcp");

        assertThat(response.get("status")).isEqualTo("error");
        assertThat(response.get("error")).isNotNull();
    }
}
