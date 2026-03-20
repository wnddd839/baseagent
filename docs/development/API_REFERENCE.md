# Base Agent Java API 参考文档

## 1. 概述

Base Agent Java 提供了 RESTful API 和 CLI 两种交互方式，用于管理任务执行、系统注册和审批流程。

## 2. REST API

### 2.1 认证

所有 API 请求（除健康检查外）都需要在请求头中包含 `X-API-Key`：

```
X-API-Key: your-api-key
```

### 2.2 任务管理 API

#### 2.2.1 提交任务

**请求**
```
POST /run
Content-Type: application/json
X-API-Key: your-api-key

{
  "prompt": "帮我处理今天的邮件"
}
```

**响应**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "running",
  "outcome": "selected",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null,
  "message": null
}
```

**状态码**
- 200: 任务提交成功
- 400: 请求参数错误或无匹配系统
- 401: 认证失败

#### 2.2.2 查询任务状态

**请求**
```
GET /run/{runId}
X-API-Key: your-api-key
```

**响应**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "succeeded",
  "outcome": "selected",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null,
  "message": null,
  "createdAt": "2026-03-15T10:30:00",
  "updatedAt": "2026-03-15T10:30:05"
}
```

**状态码**
- 200: 查询成功
- 404: 任务不存在
- 401: 认证失败

#### 2.2.3 审批通过

**请求**
```
POST /run/{runId}/approve
X-API-Key: your-api-key
```

**响应**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "running",
  "outcome": "selected",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null,
  "message": null
}
```

**状态码**
- 200: 审批成功
- 404: 任务不存在
- 409: 任务状态不允许审批
- 401: 认证失败

#### 2.2.4 拒绝任务

**请求**
```
POST /run/{runId}/reject
X-API-Key: your-api-key
```

**响应**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "failed",
  "outcome": "denied",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null,
  "message": "Task rejected by user"
}
```

**状态码**
- 200: 拒绝成功
- 404: 任务不存在
- 409: 任务状态不允许拒绝
- 401: 认证失败

#### 2.2.5 恢复任务

**请求**
```
POST /run/{runId}/resume
X-API-Key: your-api-key
```

**响应**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "running",
  "outcome": "selected",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null,
  "message": null
}
```

**状态码**
- 200: 恢复成功
- 404: 任务不存在
- 409: 任务状态不允许恢复
- 401: 认证失败

#### 2.2.6 任务列表

**请求**
```
GET /runs?limit=20
X-API-Key: your-api-key
```

**响应**
```json
[
  {
    "runId": "run_a1b2c3d4",
    "status": "succeeded",
    "outcome": "selected",
    "selectedSystem": "mail_triage",
    "pendingApprovalId": null,
    "message": null,
    "createdAt": "2026-03-15T10:30:00",
    "updatedAt": "2026-03-15T10:30:05"
  },
  {
    "runId": "run_e5f6g7h8",
    "status": "running",
    "outcome": "selected",
    "selectedSystem": "file_search",
    "pendingApprovalId": null,
    "message": null,
    "createdAt": "2026-03-15T10:25:00",
    "updatedAt": "2026-03-15T10:25:02"
  }
]
```

**状态码**
- 200: 查询成功
- 401: 认证失败

### 2.3 系统管理 API

#### 2.3.1 系统列表

**请求**
```
GET /systems
X-API-Key: your-api-key
```

**响应**
```json
[
  {
    "id": "mail_triage",
    "name": "Mail Triage System",
    "description": "Email triage and classification system",
    "keywords": ["mail", "email", "邮件", "邮箱"],
    "mode": "http",
    "endpoint": "http://localhost:8080/agent/execute",
    "riskLevel": "medium",
    "outputReviewRequired": true,
    "timeoutSeconds": 30
  },
  {
    "id": "file_search",
    "name": "File Search System",
    "description": "File search and retrieval system",
    "keywords": ["file", "search", "文件", "搜索"],
    "mode": "http",
    "endpoint": "http://localhost:8081/agent/execute",
    "riskLevel": "low",
    "outputReviewRequired": false,
    "timeoutSeconds": 10
  }
]
```

**状态码**
- 200: 查询成功
- 401: 认证失败

#### 2.3.2 创建系统

**请求**
```
POST /systems
Content-Type: application/json
X-API-Key: your-api-key

{
  "id": "mail_triage",
  "name": "Mail Triage System",
  "description": "Email triage and classification system",
  "keywords": ["mail", "email", "邮件"],
  "mode": "http",
  "endpoint": "http://localhost:8080/agent/execute",
  "inputSchema": {"type": "object"},
  "outputSchema": {"type": "object"},
  "riskLevel": "medium",
  "outputReviewRequired": true,
  "timeoutSeconds": 30
}
```

**响应**
```json
{
  "id": "mail_triage",
  "name": "Mail Triage System",
  "description": "Email triage and classification system",
  "keywords": ["mail", "email", "邮件"],
  "mode": "http",
  "endpoint": "http://localhost:8080/agent/execute",
  "inputSchema": {"type": "object"},
  "outputSchema": {"type": "object"},
  "riskLevel": "medium",
  "outputReviewRequired": true,
  "timeoutSeconds": 30
}
```

**状态码**
- 200: 创建成功
- 400: 参数错误
- 401: 认证失败
- 409: 系统已存在

#### 2.3.3 更新系统

**请求**
```
PUT /systems/{id}
Content-Type: application/json
X-API-Key: your-api-key
```

**状态码**
- 200: 更新成功
- 400: 参数错误或系统不存在
- 401: 认证失败

#### 2.3.4 删除系统

**请求**
```
DELETE /systems/{id}
X-API-Key: your-api-key
```

**状态码**
- 204: 删除成功
- 400: 系统不存在
- 401: 认证失败

### 2.4 系统健康检查

### 2.4 能力自描述 API

#### 2.4.1 能力列表

**请求**
```
GET /capabilities
X-API-Key: your-api-key
```

**按系统过滤**
```
GET /capabilities?systemId=mail_triage
X-API-Key: your-api-key
```

说明：`/capabilities` 返回系统能力清单，并额外返回全局执行路由字段 `executionMode`（来源：`agent.execution.mode`）。

**响应**
```json
[
  {
    "systemId": "mail_triage",
    "systemName": "Mail Triage System",
    "description": "Email triage and classification system",
    "mode": "http",
    "executionMode": "hybrid",
    "endpoint": "http://localhost:8080/agent/execute",
    "riskLevel": "medium",
    "outputReviewRequired": true,
    "keywords": ["mail", "email", "邮件"],
    "inputSchema": {"type": "object"},
    "outputSchema": {"type": "object"},
    "operations": ["execute"]
  }
]
```

**状态码**
- 200: 查询成功
- 401: 认证失败

### 2.5 系统健康检查

#### 2.5.1 健康检查

**请求**
```
GET /health
```

**响应**
```json
{
  "status": "UP"
}
```

**状态码**
- 200: 系统健康

## 3. CLI 命令

### 3.1 任务管理命令

#### 3.1.1 提交任务

```bash
run <prompt>
```

**示例**
```bash
run "帮我处理今天的邮件"
```

**输出**
```
Task submitted: run_a1b2c3d4
Status: running
Selected system: mail_triage
```

#### 3.1.2 查看任务详情

```bash
inspect <runId>
```

**示例**
```bash
inspect run_a1b2c3d4
```

**输出**
```
Run ID: run_a1b2c3d4
Status: succeeded
Outcome: selected
Selected system: mail_triage
Created: 2026-03-15 10:30:00
Updated: 2026-03-15 10:30:05
```

#### 3.1.3 审批通过

```bash
approve <runId>
```

**示例**
```bash
approve run_a1b2c3d4
```

**输出**
```
Task approved: run_a1b2c3d4
Status: running
```

#### 3.1.4 拒绝任务

```bash
reject <runId>
```

**示例**
```bash
reject run_a1b2c3d4
```

**输出**
```
Task rejected: run_a1b2c3d4
Status: failed
```

#### 3.1.5 恢复任务

```bash
resume <runId>
```

**示例**
```bash
resume run_a1b2c3d4
```

**输出**
```
Task resumed: run_a1b2c3d4
Status: running
```

#### 3.1.6 任务列表

```bash
list
```

**输出**
```
Recent runs:
1. run_a1b2c3d4 - mail_triage - succeeded (2026-03-15 10:30:00)
2. run_e5f6g7h8 - file_search - running (2026-03-15 10:25:00)
3. run_i9j0k1l2 - shell_command - awaiting_approval (2026-03-15 10:20:00)
```

### 3.2 系统管理命令

#### 3.2.1 系统列表

```bash
systems
```

**输出**
```
Registered systems:
1. mail_triage - Mail Triage System (http)
2. file_search - File Search System (http)
3. shell_command - Shell Command System (http)
```

## 4. 数据模型

### 4.1 RunRequest

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| prompt | String | 是 | 用户输入的任务描述 |

### 4.2 RunResponse

| 字段 | 类型 | 说明 |
|------|------|------|
| runId | String | 任务唯一标识 |
| status | String | 任务状态：created/running/succeeded/failed/awaiting_approval |
| outcome | String | 选择结果：selected/multi_system/ambiguous/denied/no_match |
| selectedSystem | String | 选中的系统 ID |
| pendingApprovalId | String | 待审批 ID |
| message | String | 附加消息 |
| createdAt | LocalDateTime | 创建时间 |
| updatedAt | LocalDateTime | 更新时间 |

### 4.3 SystemManifest

| 字段 | 类型 | 说明 |
|------|------|------|
| id | String | 系统唯一标识 |
| name | String | 系统名称 |
| description | String | 系统描述 |
| keywords | List<String> | 关键词列表 |
| mode | String | 执行模式：json_file/http |
| endpoint | String | HTTP 端点地址 |
| inputSchema | Object | 输入 JSON Schema |
| outputSchema | Object | 输出 JSON Schema |
| riskLevel | String | 风险等级：low/medium/high |
| outputReviewRequired | boolean | 是否需要输出审阅 |
| timeoutSeconds | Integer | 超时时间（秒） |

## 5. 错误处理

### 5.1 错误响应格式

```json
{
  "status": "error",
  "outcome": "no_match",
  "message": "No matching system found for prompt: 未知任务"
}
```

### 5.2 常见错误码

| 错误码 | 说明 | 解决方案 |
|--------|------|----------|
| no_match | 无匹配系统 | 检查系统注册和关键词配置 |
| validation_error | 输入验证失败 | 检查请求参数格式 |
| execution_error | 执行失败 | 检查外部系统状态和网络连接 |
| approval_required | 需要审批 | 执行审批操作 |
| timeout | 执行超时 | 检查外部系统响应时间 |

### 5.3 异常与 HTTP 状态码映射

| 异常类型 | HTTP 状态码 | 说明 |
|---------|------------|------|
| MethodArgumentNotValidException / BindException / ConstraintViolationException | 400 | 请求参数验证失败 |
| IllegalArgumentException | 400 | 请求参数非法 |
| RunNotFoundException / SystemNotFoundException / PlanNotFoundException | 404 | 资源不存在 |
| InvalidStateException | 409 | 当前状态不允许该操作 |

## 6. 配置参数

### 6.1 应用配置

| 参数 | 默认值 | 说明 |
|------|--------|------|
| server.port | 9000 | 应用端口 |
| agent.api-key | - | API 认证密钥 |
| agent.systems-dir | ./systems | 系统清单目录 |
| agent.default-risk-threshold | high | 默认风险阈值 |
| agent.http-connect-timeout-ms | 3000 | HTTP 连接超时（毫秒） |
| agent.http-read-timeout-ms | 10000 | HTTP 读取超时（毫秒） |
| agent.execution.mode | http | 执行路由模式：http \| mcp \| hybrid |

执行路由行为：
- `http`：走现有 HTTP 执行链路
- `mcp`：优先走 MCP（JSON-RPC `tools/call`）
- `hybrid`：先 MCP，失败回退 HTTP

### 6.2 LLM 配置

| 参数 | 默认值 | 说明 |
|------|--------|------|
| spring.ai.openai.api-key | - | OpenAI API 密钥 |
| spring.ai.openai.base-url | https://api.openai.com | OpenAI API 基础 URL |
| spring.ai.openai.chat.options.model | gpt-4o-mini | 使用的模型 |
| planner.llm.enabled | true | 是否启用 LLM 规划 |
| planner.llm.timeout-seconds | 30 | LLM 调用超时（秒） |
| planner.llm.max-retries | 2 | 最大重试次数 |
| planner.llm.fallback-on-error | true | 错误时是否回退 |
| planner.llm.max-steps | 10 | 最大步骤数 |

### 6.3 选择器配置

| 参数 | 默认值 | 说明 |
|------|--------|------|
| selector.semantic-enabled | true | 是否启用语义匹配 |
| selector.confidence-threshold | 0.8 | 置信度阈值 |
| selector.max-candidates | 3 | 最大候选数 |
| selector.fallback-enabled | true | 是否启用回退机制 |
| selector.cache-ttl-minutes | 5 | 缓存 TTL（分钟） |

## 7. 示例

### 7.1 完整任务流程示例

1. **提交任务**
   ```bash
   curl -X POST http://localhost:9000/run \
     -H "Content-Type: application/json" \
     -H "X-API-Key: your-api-key" \
     -d '{"prompt": "帮我处理今天的邮件"}'
   ```

2. **查询任务状态**
   ```bash
   curl http://localhost:9000/run/run_a1b2c3d4 \
     -H "X-API-Key: your-api-key"
   ```

3. **如果需要审批，执行审批**
   ```bash
   curl -X POST http://localhost:9000/run/run_a1b2c3d4/approve \
     -H "X-API-Key: your-api-key"
   ```

4. **查看最终结果**
   ```bash
   curl http://localhost:9000/run/run_a1b2c3d4 \
     -H "X-API-Key: your-api-key"
   ```

### 7.2 系统注册示例

创建 `systems/systems_guide.yaml` 文件：

```yaml
version: 1
systems:
  - id: my_app
    name: My Application
    description: 我的业务应用
    keywords:
      - 业务
      - 处理
      - 应用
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

## 8. 最佳实践

### 8.1 API 使用建议

1. **错误处理**：始终检查响应状态码和错误消息
2. **重试机制**：对于临时性错误（如网络超时），实现指数退避重试
3. **日志记录**：记录所有 API 调用和响应，便于调试
4. **监控告警**：监控 API 调用成功率和响应时间

### 8.2 系统接入建议

1. **幂等性设计**：确保外部系统操作是幂等的
2. **超时处理**：设置合理的超时时间，避免长时间阻塞
3. **错误处理**：提供清晰的错误消息和状态码
4. **日志记录**：记录所有请求和响应，便于问题排查

### 8.3 安全建议

1. **API 密钥管理**：定期轮换 API 密钥，避免硬编码
2. **输入验证**：验证所有输入参数，防止注入攻击
3. **访问控制**：限制 API 访问权限，遵循最小权限原则
4. **审计日志**：记录所有操作，便于安全审计

## 9. 故障排除

### 9.1 常见问题

1. **401 认证失败**
   - 检查 `X-API-Key` 请求头是否正确
   - 检查 `agent.api-key` 配置是否匹配

2. **400 请求错误**
   - 检查请求体格式是否正确
   - 检查必需字段是否缺失

3. **500 服务器错误**
   - 检查应用日志获取详细错误信息
   - 检查外部系统是否可用

### 9.2 调试技巧

1. **启用调试日志**
   ```yaml
   logging:
     level:
       com.baseagent: DEBUG
   ```

2. **使用 curl 调试**
   ```bash
   curl -v -X POST http://localhost:9000/run \
     -H "Content-Type: application/json" \
     -H "X-API-Key: your-api-key" \
     -d '{"prompt": "测试任务"}'
   ```

3. **检查应用状态**
   ```bash
   curl http://localhost:9000/health
   curl http://localhost:9000/actuator/health
   ```

---

## 总结

Base Agent Java 提供了完整的 REST API 和 CLI 命令，支持任务管理、系统注册和审批流程。通过遵循本文档中的最佳实践，可以有效地集成和使用 Base Agent Java 系统。