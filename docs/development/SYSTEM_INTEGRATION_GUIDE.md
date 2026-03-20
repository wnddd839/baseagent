# Base Agent Java 系统接入指南

## 1. 概述

本指南详细说明如何将外部系统接入 Base Agent Java，实现"无侵入式快速接入"的目标。

## 2. 接入原则

### 2.1 核心理念

| 理念 | 说明 |
|------|------|
| **零侵入** | 外部系统只需复制一个 Controller 文件，不改任何业务代码，不引入额外依赖 |
| **简单至上** | 接入流程不超过三步，十分钟内跑通 |
| **可治理** | 内置审批机制、审计日志、可中断恢复，满足企业合规需求 |
| **工程复用** | Agent 底座与业务系统完全解耦，可同时调度成百上千个异构系统 |

### 2.2 适用场景

适合封装为 `system` 的对象包括：

1. Spring Boot 服务
2. 本地 CLI 工具
3. Python 项目
4. Node.js 服务
5. 已有 HTTP API 的内部应用
6. 可通过文件或标准输入输出交互的脚本系统

## 3. 接入流程

### 3.1 三步接入流程

#### Step 1：创建 Controller 文件

在你的项目中创建一个标准的 HTTP 端点，用于接收 Agent 的调用请求。

**Spring Boot 项目示例：**

```java
package com.example.controller;

import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/agent")
public class AgentController {

    @PostMapping("/execute")
    public Map<String, Object> execute(@RequestBody Map<String, Object> input) {
        // 1. 提取参数
        String action = (String) input.get("action");
        Map<String, Object> params = (Map<String, Object>) input.get("params");
        Map<String, Object> context = (Map<String, Object>) input.get("context");
        
        // 2. 执行业务逻辑
        Map<String, Object> result = processRequest(action, params, context);
        
        // 3. 返回标准格式响应
        return Map.of(
            "status", "success",
            "output", result,
            "metadata", Map.of("duration_ms", System.currentTimeMillis() - startTime)
        );
    }
    
    private Map<String, Object> processRequest(String action, Map<String, Object> params, Map<String, Object> context) {
        // 实现你的业务逻辑
        return Map.of("result", "处理完成");
    }
}
```

**Python Flask 项目示例：**

```python
from flask import Flask, request, jsonify

app = Flask(__name__)

@app.route('/agent/execute', methods=['POST'])
def execute():
    # 1. 提取参数
    data = request.get_json()
    action = data.get('action')
    params = data.get('params', {})
    context = data.get('context', {})
    
    # 2. 执行业务逻辑
    result = process_request(action, params, context)
    
    # 3. 返回标准格式响应
    return jsonify({
        'status': 'success',
        'output': result,
        'metadata': {'duration_ms': 1500}
    })

def process_request(action, params, context):
    # 实现你的业务逻辑
    return {'result': '处理完成'}

if __name__ == '__main__':
    app.run(port=8080)
```

**Node.js Express 项目示例：**

```javascript
const express = require('express');
const app = express();

app.use(express.json());

app.post('/agent/execute', (req, res) => {
    // 1. 提取参数
    const { action, params, context } = req.body;
    
    // 2. 执行业务逻辑
    const result = processRequest(action, params, context);
    
    // 3. 返回标准格式响应
    res.json({
        status: 'success',
        output: result,
        metadata: { duration_ms: 1500 }
    });
});

function processRequest(action, params, context) {
    // 实现你的业务逻辑
    return { result: '处理完成' };
}

app.listen(8080, () => {
    console.log('Server running on port 8080');
});
```

#### Step 2：注册到 Agent

在 Base Agent Java 的 `systems/` 目录下创建系统清单文件。

**方式一：统一清单文件**

编辑 `systems/systems_guide.yaml` 文件：

```yaml
version: 1
systems:
  - id: my_system
    name: My Business System
    description: 我的业务系统，处理各种业务数据
    keywords:
      - 业务
      - 处理
      - 数据
    mode: http
    endpoint: http://localhost:8080/agent/execute
    risk_level: low
    timeout: 30
    input_schema:
      type: object
      properties:
        action:
          type: string
          description: 执行动作
        params:
          type: object
          description: 参数
      required:
        - action
    output_schema:
      type: object
      properties:
        status:
          type: string
        output:
          type: object
```

**方式二：单独清单文件**

创建 `systems/my_system/system.yaml` 文件：

```yaml
id: my_system
name: My Business System
description: 我的业务系统，处理各种业务数据
keywords:
  - 业务
  - 处理
  - 数据
mode: http
endpoint: http://localhost:8080/agent/execute
risk_level: low
timeout: 30
input_schema:
  type: object
  properties:
    action:
      type: string
      description: 执行动作
    params:
      type: object
      description: 参数
  required:
    - action
output_schema:
  type: object
  properties:
    status:
      type: string
    output:
      type: object
```

#### Step 3：启动并运行

1. 启动你的业务系统
2. 启动 Base Agent Java
3. 通过 CLI 或 API 提交任务

```bash
# 启动你的业务系统
cd your-project
mvn spring-boot:run  # 或其他启动命令

# 启动 Base Agent Java
cd base-agent-java
mvn spring-boot:run

# 通过 CLI 提交任务
run "帮我处理业务数据"
```

### 3.2 验证接入

1. **检查系统注册**
   ```bash
   curl http://localhost:9000/systems -H "X-API-Key: your-api-key"
   ```

2. **测试系统调用**
   ```bash
   curl -X POST http://localhost:9000/run \
     -H "Content-Type: application/json" \
     -H "X-API-Key: your-api-key" \
     -d '{"prompt": "测试我的系统"}'
   ```

3. **查看执行结果**
   ```bash
   curl http://localhost:9000/run/{runId} -H "X-API-Key: your-api-key"
   ```

## 4. 接口规范

### 4.1 请求格式

外部系统需要接收以下格式的请求：

```json
{
  "system_id": "my_system",
  "action": "process_data",
  "params": {
    "data": "example",
    "options": {
      "format": "json"
    }
  },
  "context": {
    "user_id": "user123",
    "run_id": "run_xxx",
    "timestamp": "2026-03-15T10:30:00Z"
  }
}
```

**字段说明：**

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| system_id | String | 是 | 系统标识符 |
| action | String | 是 | 执行动作 |
| params | Object | 否 | 业务参数 |
| context | Object | 否 | 执行上下文 |

### 4.2 响应格式

外部系统需要返回以下格式的响应：

```json
{
  "status": "success",
  "output": {
    "result": "处理完成",
    "data": {
      "processed_count": 10,
      "failed_count": 0
    }
  },
  "metadata": {
    "duration_ms": 1500,
    "timestamp": "2026-03-15T10:30:01Z"
  }
}
```

**字段说明：**

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| status | String | 是 | 执行状态：success/error |
| output | Object | 是 | 执行结果 |
| metadata | Object | 否 | 元数据信息 |

### 4.3 错误响应

当执行失败时，返回错误响应：

```json
{
  "status": "error",
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "缺少必需参数: action"
  },
  "metadata": {
    "duration_ms": 100,
    "timestamp": "2026-03-15T10:30:00Z"
  }
}
```

## 5. 系统清单详解

### 5.1 基本字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| id | String | 是 | 系统唯一标识符 |
| name | String | 是 | 系统显示名称 |
| description | String | 否 | 系统详细描述 |
| version | String | 否 | 系统版本号 |

### 5.2 匹配字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| keywords | List<String> | 否 | 关键词列表，用于系统匹配 |
| capabilities | List<String> | 否 | 能力列表 |
| examples | List<String> | 否 | 示例任务描述 |

### 5.3 运行字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| mode | String | 否 | 执行模式：http/json_file |
| endpoint | String | 否 | HTTP 端点地址 |
| startup_command | String | 否 | 启动命令 |
| shutdown_command | String | 否 | 停止命令 |
| timeout | Integer | 否 | 超时时间（秒） |

### 5.4 接口字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| input_schema | Object | 否 | 输入 JSON Schema |
| output_schema | Object | 否 | 输出 JSON Schema |

### 5.5 审批字段

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| risk_level | String | 否 | 风险等级：low/medium/high |
| output_review_required | boolean | 否 | 是否需要输出审阅 |
| approval_points | List<String> | 否 | 审批点列表 |

### 5.6 完整示例

```yaml
id: mail_triage
name: Mail Triage System
description: Email triage and classification system
version: 1.0.0
keywords:
  - mail
  - email
  - 邮件
  - 邮箱
capabilities:
  - email_classification
  - priority_detection
  - auto_reply
examples:
  - "帮我处理今天的邮件"
  - "分类收件箱中的邮件"
  - "标记重要邮件"
mode: http
endpoint: http://localhost:8080/agent/execute
startup_command: "java -jar mail-triage.jar"
shutdown_command: "kill $(cat mail-triage.pid)"
timeout: 30
input_schema:
  type: object
  properties:
    action:
      type: string
      enum: ["triage", "classify", "reply"]
    params:
      type: object
      properties:
        folder:
          type: string
          description: "邮件文件夹"
        count:
          type: integer
          description: "处理数量"
  required:
    - action
output_schema:
  type: object
  properties:
    status:
      type: string
    output:
      type: object
      properties:
        emails:
          type: array
        summary:
          type: string
risk_level: medium
output_review_required: true
approval_points:
  - "auto_reply"
```

## 6. 高级配置

### 6.1 多环境配置

为不同环境创建不同的系统清单：

```yaml
# systems/systems_guide-dev.yaml
version: 1
systems:
  - id: my_system_dev
    name: My System (Dev)
    endpoint: http://localhost:8080/agent/execute
    risk_level: low

# systems/systems_guide-prod.yaml
version: 1
systems:
  - id: my_system_prod
    name: My System (Prod)
    endpoint: http://prod-server:8080/agent/execute
    risk_level: high
    output_review_required: true
```

### 6.2 动态配置

使用环境变量动态配置系统清单：

```yaml
version: 1
systems:
  - id: my_system
    name: My System
    endpoint: ${MY_SYSTEM_ENDPOINT:http://localhost:8080/agent/execute}
    timeout: ${MY_SYSTEM_TIMEOUT:30}
```

### 6.3 健康检查

在系统清单中添加健康检查配置：

```yaml
id: my_system
name: My System
health_check:
  endpoint: http://localhost:8080/health
  interval: 30
  timeout: 5
  retries: 3
```

## 7. 最佳实践

### 7.1 接口设计

1. **幂等性设计**：确保操作是幂等的，避免重复执行
2. **参数验证**：验证所有输入参数，提供清晰的错误消息
3. **超时处理**：设置合理的超时时间，避免长时间阻塞
4. **错误处理**：提供详细的错误信息和状态码

### 7.2 性能优化

1. **连接池**：使用连接池管理数据库和外部服务连接
2. **缓存**：缓存频繁访问的数据，减少重复计算
3. **异步处理**：对于耗时操作，考虑异步处理
4. **资源限制**：限制并发请求数，避免资源耗尽

### 7.3 安全考虑

1. **输入验证**：验证所有输入，防止注入攻击
2. **认证授权**：实现适当的认证和授权机制
3. **日志记录**：记录所有操作，便于审计和调试
4. **敏感信息**：避免在日志中记录敏感信息

### 7.4 监控告警

1. **健康检查**：实现健康检查端点
2. **指标收集**：收集关键性能指标
3. **日志聚合**：集中收集和分析日志
4. **告警机制**：设置关键指标的告警阈值

## 8. 故障排除

### 8.1 常见问题

1. **系统注册失败**
   - 检查 YAML 文件格式是否正确
   - 检查系统目录路径配置
   - 检查文件权限

2. **系统调用失败**
   - 检查外部系统是否正常运行
   - 检查网络连接
   - 检查端点地址是否正确

3. **响应格式错误**
   - 检查响应是否符合标准格式
   - 检查必需字段是否缺失
   - 检查数据类型是否正确

### 8.2 调试技巧

1. **启用调试日志**
   ```yaml
   logging:
     level:
       com.baseagent: DEBUG
   ```

2. **使用 curl 测试**
   ```bash
   curl -X POST http://localhost:8080/agent/execute \
     -H "Content-Type: application/json" \
     -d '{"action": "test", "params": {}}'
   ```

3. **检查系统状态**
   ```bash
   curl http://localhost:9000/systems -H "X-API-Key: your-api-key"
   ```

## 9. 示例项目

### 9.1 Spring Boot 示例

完整的 Spring Boot 接入示例：

```java
package com.example.controller;

import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/agent")
public class AgentController {

    @PostMapping("/execute")
    public Map<String, Object> execute(@RequestBody Map<String, Object> input) {
        long startTime = System.currentTimeMillis();
        
        try {
            // 提取参数
            String action = (String) input.get("action");
            Map<String, Object> params = (Map<String, Object>) input.get("params");
            Map<String, Object> context = (Map<String, Object>) input.get("context");
            
            // 验证参数
            if (action == null || action.isEmpty()) {
                return createErrorResponse("VALIDATION_ERROR", "缺少必需参数: action");
            }
            
            // 执行业务逻辑
            Map<String, Object> result = processAction(action, params, context);
            
            // 返回成功响应
            return createSuccessResponse(result, startTime);
            
        } catch (Exception e) {
            return createErrorResponse("EXECUTION_ERROR", e.getMessage());
        }
    }
    
    private Map<String, Object> processAction(String action, Map<String, Object> params, Map<String, Object> context) {
        Map<String, Object> result = new HashMap<>();
        
        switch (action) {
            case "process_data":
                result.put("processed", true);
                result.put("count", params.get("count"));
                break;
            case "generate_report":
                result.put("report_url", "http://example.com/report.pdf");
                break;
            default:
                throw new IllegalArgumentException("未知操作: " + action);
        }
        
        return result;
    }
    
    private Map<String, Object> createSuccessResponse(Map<String, Object> output, long startTime) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "success");
        response.put("output", output);
        response.put("metadata", Map.of(
            "duration_ms", System.currentTimeMillis() - startTime,
            "timestamp", java.time.Instant.now().toString()
        ));
        return response;
    }
    
    private Map<String, Object> createErrorResponse(String code, String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "error");
        response.put("error", Map.of(
            "code", code,
            "message", message
        ));
        response.put("metadata", Map.of(
            "duration_ms", 0,
            "timestamp", java.time.Instant.now().toString()
        ));
        return response;
    }
}
```

### 9.2 系统清单示例

```yaml
version: 1
systems:
  - id: data_processor
    name: Data Processor System
    description: 数据处理系统，支持多种数据格式处理
    keywords:
      - 数据
      - 处理
      - 分析
    mode: http
    endpoint: http://localhost:8080/agent/execute
    risk_level: low
    timeout: 60
    input_schema:
      type: object
      properties:
        action:
          type: string
          enum: ["process_data", "generate_report", "validate_data"]
        params:
          type: object
          properties:
            data:
              type: string
              description: "待处理数据"
            format:
              type: string
              enum: ["json", "csv", "xml"]
              description: "数据格式"
          required:
            - data
      required:
        - action
    output_schema:
      type: object
      properties:
        status:
          type: string
        output:
          type: object
          properties:
            processed:
              type: boolean
            count:
              type: integer
            report_url:
              type: string
```

## 10. 总结

通过本指南，你应该能够：

1. 理解 Base Agent Java 的系统接入原理
2. 按照三步流程快速接入外部系统
3. 配置系统清单文件
4. 实现标准的请求/响应格式
5. 应用最佳实践和故障排除技巧

Base Agent Java 的"无侵入式快速接入"设计使得外部系统可以轻松集成，无需修改现有业务代码，只需提供标准的 HTTP 端点即可被 Agent 调用。