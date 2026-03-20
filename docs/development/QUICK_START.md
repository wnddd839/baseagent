# Base Agent Java 快速入门指南

## 1. 项目简介

Base Agent Java 是一个企业级 **Agentic AI Runtime**，旨在将"执行层"与"决策层"彻底分离，打造零侵入、三步接入的企业级 AI 代理运行时。

## 2. 环境准备

### 2.1 系统要求

- Java 17+
- Maven 3.6+
- Git

### 2.2 克隆项目

```bash
git clone <repository-url>
cd base-agent-java
```

## 3. 快速启动

### 3.1 编译项目

```bash
mvn clean compile
```

### 3.2 运行测试

```bash
mvn test
```

### 3.3 启动应用

```bash
# 使用 Maven 运行
mvn spring-boot:run

# 或使用打包后的 JAR 文件
mvn package
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar
```

应用启动后，默认监听端口 9000。

## 4. 配置说明

### 4.1 基本配置

编辑 `src/main/resources/application.yml` 文件：

```yaml
server:
  port: 9000

spring:
  application:
    name: base-agent-java
  datasource:
    url: jdbc:h2:mem:agentdb
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false

spring.ai:
  openai:
    api-key: ${OPENAI_API_KEY:}
    base-url: ${OPENAI_BASE_URL:https://api.openai.com}
    chat:
      options:
        model: ${OPENAI_MODEL:gpt-4o-mini}

agent:
  workspace: ./data
  systems-dir: ./systems
  default-risk-threshold: high
  http-connect-timeout-ms: 3000
  http-read-timeout-ms: 10000
  api-key: ${AGENT_API_KEY:}
```

### 4.2 环境变量配置

```bash
# 设置 OpenAI API Key（可选）
export OPENAI_API_KEY=your-api-key

# 设置 Agent API Key（可选）
export AGENT_API_KEY=your-agent-api-key

# 设置 Spring Profiles（可选）
export SPRING_PROFILES_ACTIVE=dev
```

## 5. 外部系统接入

### 5.1 三步接入流程

#### Step 1：创建 Controller 文件

在你的 Spring Boot 项目中创建一个 Controller：

```java
@RestController
@RequestMapping("/agent")
public class AgentController {

    @PostMapping("/execute")
    public Map<String, Object> execute(@RequestBody Map<String, Object> input) {
        // 你的业务逻辑
        String action = (String) input.get("action");
        Map<String, Object> params = (Map<String, Object>) input.get("params");

        // 返回标准格式
        return Map.of(
            "status", "success",
            "output", Map.of("result", "处理完成")
        );
    }
}
```

#### Step 2：注册到 Agent

在 `systems/` 目录下创建 `systems_guide.yaml` 文件：

```yaml
version: 1
systems:
  - id: my_system
    name: My System
    description: 我的业务系统
    keywords:
      - 业务
      - 处理
    mode: http
    endpoint: http://localhost:8080/agent/execute
    risk_level: low
    timeout: 30
```

#### Step 3：启动并运行

```bash
# 启动你的业务系统
# 启动 Base Agent Java
mvn spring-boot:run

# 通过 CLI 提交任务
run "帮我处理业务数据"
```

### 5.2 请求/响应格式

**请求格式：**
```json
{
  "system_id": "my_system",
  "action": "process_data",
  "params": { "data": "example" },
  "context": { "user_id": "user123", "run_id": "run_xxx" }
}
```

**响应格式：**
```json
{
  "status": "success",
  "output": { "result": "处理完成" },
  "metadata": { "duration_ms": 1500 }
}
```

## 6. CLI 命令使用

### 6.1 基本命令

```bash
# 提交任务
run "帮我处理今天的邮件"

# 查看任务详情
inspect run_a1b2c3d4

# 审批通过
approve run_a1b2c3d4

# 拒绝任务
reject run_a1b2c3d4

# 恢复任务
resume run_a1b2c3d4

# 列出已注册系统
systems

# 列出最近运行
list
```

### 6.2 REST API 使用

```bash
# 提交任务
curl -X POST http://localhost:9000/run \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -d '{"prompt": "帮我处理今天的邮件"}'

# 查询任务状态
curl http://localhost:9000/run/run_a1b2c3d4 \
  -H "X-API-Key: your-api-key"

# 审批通过
curl -X POST http://localhost:9000/run/run_a1b2c3d4/approve \
  -H "X-API-Key: your-api-key"
```

## 7. 系统注册详解

### 7.1 系统清单文件

在 `systems/` 目录下可以创建两种类型的系统清单文件：

1. **统一清单文件**：`systems_guide.yaml`
2. **单独清单文件**：`<system-id>/system.yaml`

### 7.2 系统清单字段说明

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| id | String | 是 | 系统唯一标识 |
| name | String | 是 | 系统名称 |
| description | String | 否 | 系统描述 |
| keywords | List<String> | 否 | 关键词列表 |
| mode | String | 否 | 执行模式：json_file/http |
| endpoint | String | 否 | HTTP 端点地址 |
| inputSchema | Object | 否 | 输入 JSON Schema |
| outputSchema | Object | 否 | 输出 JSON Schema |
| riskLevel | String | 否 | 风险等级：low/medium/high |
| outputReviewRequired | boolean | 否 | 是否需要输出审阅 |
| timeout | Integer | 否 | 超时时间（秒） |

### 7.3 示例系统清单

```yaml
version: 1
systems:
  - id: mail_triage
    name: Mail Triage System
    description: Email triage and classification system
    keywords:
      - mail
      - email
      - 邮件
      - 邮箱
    mode: http
    endpoint: http://localhost:8080/agent/execute
    risk_level: medium
    output_review_required: true
    timeout: 30

  - id: file_search
    name: File Search System
    description: File search and retrieval system
    keywords:
      - file
      - search
      - 文件
      - 搜索
    mode: http
    endpoint: http://localhost:8081/agent/execute
    risk_level: low
    timeout: 10
```

## 8. 常见问题

### 8.1 应用启动失败

1. **检查 Java 版本**
   ```bash
   java -version
   ```
   确保使用 Java 17 或更高版本。

2. **检查端口占用**
   ```bash
   netstat -ano | findstr :9000
   ```
   如果端口被占用，修改 `application.yml` 中的端口配置。

3. **检查数据库连接**
   确保 H2 数据库配置正确，或检查 PostgreSQL 连接信息。

### 8.2 系统注册失败

1. **检查 YAML 文件格式**
   ```bash
   # 验证 YAML 文件格式
   python -c "import yaml; yaml.safe_load(open('systems/systems_guide.yaml'))"
   ```

2. **检查系统目录路径**
   确保 `systems-dir` 配置正确。

3. **检查文件权限**
   确保应用有读取系统清单文件的权限。

### 8.3 LLM 调用失败

1. **检查 API Key 配置**
   ```bash
   echo $OPENAI_API_KEY
   ```

2. **检查网络连接**
   ```bash
   curl -I https://api.openai.com
   ```

3. **检查 API 调用频率限制**
   查看 OpenAI 控制台的使用情况。

## 9. 开发建议

### 9.1 代码规范

1. 遵循 Google Java Style Guide
2. 使用 Lombok 减少样板代码
3. 编写完整的 JavaDoc 注释
4. 保持测试覆盖率 ≥ 80%

### 9.2 测试策略

1. **单元测试**：测试单个类或方法的功能
2. **集成测试**：测试多个组件之间的交互
3. **端到端测试**：测试完整的业务流程

### 9.3 调试技巧

1. **启用调试日志**
   ```yaml
   logging:
     level:
       com.baseagent: DEBUG
   ```

2. **使用 Spring Boot DevTools**
   ```xml
   <dependency>
       <groupId>org.springframework.boot</groupId>
       <artifactId>spring-boot-devtools</artifactId>
       <scope>runtime</scope>
       <optional>true</optional>
   </dependency>
   ```

3. **远程调试**
   ```bash
   java -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005 -jar app.jar
   ```

## 10. 下一步

1. 阅读完整的 [开发指南](DEVELOPMENT_GUIDE.md)
2. 查看 [API 文档](../README.md#6-api-设计)
3. 了解 [系统架构](../README.md#2-技术架构)
4. 参与 [贡献指南](../README.md#17-贡献指南)

---

## 总结

通过本快速入门指南，你应该能够：

1. 成功启动 Base Agent Java 应用
2. 配置基本的运行环境
3. 接入外部系统
4. 使用 CLI 和 REST API 提交任务
5. 解决常见的启动和运行问题

如果遇到问题，请查看 [故障排除](../README.md#16-故障排除) 部分或提交 Issue。