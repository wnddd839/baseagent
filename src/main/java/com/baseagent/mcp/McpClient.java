package com.baseagent.mcp;

import java.util.Map;

public interface McpClient {

    Map<String, Object> toolsList(String endpoint);

    Map<String, Object> toolsCall(String endpoint, String toolName, Map<String, Object> arguments);
}
