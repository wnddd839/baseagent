# Base Agent Java 开发指南

## 1. 项目概述

### 1.1 项目定位

Base Agent Java 是一个企业级 **Agentic AI Runtime**，旨在将"执行层"与"决策层"彻底分离，打造零侵入、三步接入的企业级 AI 代理运行时。

### 1.2 核心理念

| 理念 | 说明 |
|------|------|
| **零侵入** | 外部系统只需复制一个 Controller 文件，不改任何业务代码，不引入额外依赖 |
| **简单至上** | 接入流程不超过三步，十分钟内跑通 |
| **可治理** | 内置审批机制、审计日志、可中断恢复，满足企业合规需求 |
| **工程复用** | Agent 底座与业务系统完全解耦，可同时调度成百上千个异构系统 |

### 1.3 与 Python 版对比

| 维度 | Python 版 | Java 版 (Spring AI) |
|------|-----------|---------------------|
| 语言 | Python | Java 17+ |
| 框架 | 纯 Python | Spring Boot 3.x |
| 生态 | 轻量，自建 | Spring 生态，丰富组件 |
| 持久化 | SQLite | H2 (开发) / PostgreSQL (生产) |
| Planner | 规则匹配 + LLM | LLM 动态规划 (Spring AI) |
| 状态机 | 简单 | Spring Statemachine |
| 部署 | pip install | JAR 部署 |
| 接入复杂度 | 极低 | 保持极低 |

---

## 2. 技术架构

### 2.1 系统架构图

```mermaid
flowchart TD
    subgraph "Agent Core (Java/Spring Boot)"
        CLI[CLI / REST API] --> Planner[LLM Planner]
        Planner --> Policy[Policy Engine]
        Policy --> Executor[Execution Engine]
        Executor --> Persistence[(H2 Database)]
        Executor --> Events[Event Stream]
        Executor --> HTTP[HTTP Client]
    end

    subgraph "外部系统群"
        HTTP --> Sys1[Spring Boot App<br/>/agent/execute]
        HTTP --> Sys2[Python Flask App<br/>/agent/execute]
        HTTP --> Sys3[Node.js Express<br/>/agent/execute]
        HTTP --> Sys4[任何 HTTP 服务<br/>/agent/execute]
    end
```

### 2.2 数据流向

1. 用户通过 CLI 输入 `run "帮我处理今天的业务数据"`
2. CLI 将请求转发给 Planner
3. Planner 调用 LLM 生成 `ExecutionPlan`
4. Policy Engine 检查每个步骤的风险等级：高风险 → awaiting_approval
5. Execution Engine 通过 HTTP 调用外部系统的 `/agent/execute` 端点
6. 执行结果存入数据库，事件流输出
7. CLI 输出结果摘要

### 2.3 核心模块职责

| 模块 | 职责 | 实现方式 |
|------|------|----------|
| CLI/API | 接收用户输入，返回执行结果，提供管理接口 | Spring Shell + Spring Web |
| Planner | 将用户意图解析为结构化的 ExecutionPlan | Spring AI ChatClient |
| Policy Engine | 根据 risk_level 判断是否需要审批 | 自定义规则引擎 |
| Execution Engine | 按计划执行步骤，调用外部系统，处理结果 | Spring RestClient |
| Persistence | 存储运行记录、计划、步骤、审批事件 | Spring Data JPA + H2 |
| System Registry | 管理外部系统的注册信息 | 本地 YAML 加载 |
| Observability | 输出结构化日志、指标 | Micrometer + 日志 |

---

## 3. 技术栈选型

| 类别 | 技术 | 说明 |
|------|------|------|
| 开发语言 | Java 17+ | 利用现代 Java 特性，兼容 Spring Boot 3.x |
| 核心框架 | Spring Boot 3.4.1 | 提供依赖注入、配置管理、Web 服务等基础能力 |
| AI 集成 | Spring AI 1.0.0-M6 | 统一调用大模型（支持 OpenAI、通义、Ollama 等） |
| 规划与工具 | Spring AI ChatClient | 调用 LLM 生成结构化计划 |
| 持久化 | Spring Data JPA + H2 | 存储运行记录、计划、步骤、事件 |
| HTTP 客户端 | Spring RestClient | 同步调用外部系统端点 |
| CLI 框架 | Spring Shell 3.2.4 | 提供命令行交互 |
| 审批接口 | Spring Web | 提供 REST API |

---

## 4. 项目结构

```
base-agent-java/
├── pom.xml                          # Maven 配置
├── src/main/java/com/baseagent/
│   ├── BaseAgentApplication.java    # 应用入口
│   ├── config/
│   │   └── AgentProperties.java     # 配置属性
│   ├── controller/
│   │   └── AgentController.java     # REST API 控制器
│   ├── shell/
│   │   └── AgentShellCommands.java # Spring Shell CLI 命令
│   ├── service/
│   │   ├── PlannerService.java      # LLM 规划服务
│   │   ├── ExecutionService.java    # 执行引擎服务
│   │   ├── SystemRegistryService.java # 系统注册服务
│   │   └── PolicyService.java      # 策略引擎服务
│   ├── repository/
│   │   ├── RunRepository.java       # 运行记录仓储
│   │   ├── PlanRepository.java      # 执行计划仓储
│   │   └── ApprovalRepository.java # 审批请求仓储
│   ├── model/
│   │   ├── RunRecord.java          # 任务记录实体
│   │   ├── ExecutionPlan.java      # 执行计划实体
│   │   ├── PlanStep.java           # 计划步骤
│   │   ├── ApprovalRequest.java    # 审批请求实体
│   │   ├── SystemManifest.java     # 系统清单
│   │   └── InputBinding.java       # 输入绑定
│   ├── executor/
│   │   └── HttpExecutor.java       # HTTP 执行器
│   └── dto/
│       ├── RunRequest.java         # 运行请求 DTO
│       └── RunResponse.java         # 运行响应 DTO
└── src/main/resources/
    ├── application.yml              # 应用配置
    └── systems/
        └── systems_guide.yaml       # 系统清单配置
```

---

## 5. 数据模型

### 5.1 RunRecord（任务记录）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| runId | String | 任务唯一标识 |
| userInput | String | 用户输入 |
| status | String | 状态：created/running/succeeded/failed/awaiting_approval |
| currentStep | String | 当前步骤 ID |
| selectedSystem | String | 选中的系统 |
| systemIds | String | 多系统时的主系统 ID 列表 |
| pendingApprovalId | String | 待审批 ID |
| outcome | String | 选择结果：selected/multi_system/ambiguous/denied/no_match |
| artifactRefs | String | 产物引用（JSON 数组） |
| resumeCount | int | 恢复次数 |
| createdAt | LocalDateTime | 创建时间 |
| updatedAt | LocalDateTime | 更新时间 |

### 5.2 ExecutionPlan（执行计划）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| planId | String | 计划唯一标识 |
| runId | String | 关联的任务 ID |
| planJson | String | 计划 JSON 内容 |
| status | String | 状态：pending/running/completed/failed |
| createdAt | LocalDateTime | 创建时间 |

### 5.3 ApprovalRequest（审批请求）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| approvalId | String | 审批唯一标识 |
| runId | String | 关联的任务 ID |
| stepId | String | 关联的步骤 ID |
| status | String | 状态：pending/approved/rejected |
| requestedAt | LocalDateTime | 请求时间 |
| resolvedAt | LocalDateTime | 解决时间 |

### 5.4 SystemManifest（系统清单）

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

---

## 6. API 设计

### 6.1 REST API

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /run | 提交任务（需 X-API-Key） |
| GET | /run/{runId} | 查询任务状态（需 X-API-Key） |
| POST | /run/{runId}/approve | 审批通过（需 X-API-Key） |
| POST | /run/{runId}/reject | 拒绝任务（需 X-API-Key） |
| POST | /run/{runId}/resume | 恢复执行（需 X-API-Key） |
| GET | /runs | 任务列表（需 X-API-Key） |
| GET | /systems | 系统列表（需 X-API-Key） |
| GET | /health | 健康检查（免鉴权） |

### 6.2 请求/响应格式

**POST /run 请求：**
```json
{
  "prompt": "帮我处理今天的邮件"
}
```

**POST /run 响应：**
```json
{
  "runId": "run_a1b2c3d4",
  "status": "running",
  "outcome": "selected",
  "selectedSystem": "mail_triage",
  "pendingApprovalId": null
}
```

---

## 7. CLI 命令设计

| 命令 | 说明 |
|------|------|
| run \<prompt\> | 提交任务 |
| inspect \<runId\> | 查看任务详情 |
| approve \<runId\> | 审批通过 |
| reject \<runId\> | 拒绝任务 |
| resume \<runId\> | 恢复任务 |
| systems | 列出已注册系统 |
| list | 列出最近运行 |

---

## 8. 外部系统接入

### 8.1 三步接入流程

**Step 1：复制 Controller 文件**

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

**Step 2：注册到 Agent**

```bash
# 通过系统清单文件注册（示例：编辑 systems_guide.yaml / system.yaml）
# 当前版本未提供 init-system CLI 命令
```

**Step 3：启动并运行**

```bash
base-agent-java run "帮我处理数据"
```

### 8.2 请求/响应格式

**请求格式：**
```json
{
  "system_id": "my_app",
  "action": "triage_emails",
  "params": { "folder": "inbox", "count": 10 },
  "context": { "user_id": "user123", "run_id": "run_xxx" }
}
```

**响应格式：**
```json
{
  "status": "success",
  "output": { "emails": [...], "summary": "10 封邮件已处理" },
  "metadata": { "duration_ms": 1500 }
}
```

---

## 9. 当前实现状态

### 9.1 已完成功能 ✅

| 模块 | 功能 | 状态 |
|------|------|------|
| **项目结构** | Maven 项目 + Spring Boot 3.4.1 | ✅ 完成 |
| **数据模型** | RunRecord, ExecutionPlan, PlanStep, ApprovalRequest | ✅ 完成 |
| **Repository** | JPA 接口实现 | ✅ 完成 |
| **System Registry** | YAML 加载 + 关键词匹配 | ✅ 完成 |
| **Planner** | LLM 规划 (Spring AI) + Fallback 简单规划 | ✅ 完成 |
| **Policy Engine** | risk_level 审批判断 | ✅ 完成 |
| **Execution Engine** | 步骤执行 + HTTP 调用 | ✅ 完成 |
| **REST API** | /run, /run/{id}, /approve, /run/{runId}/reject, /resume | ✅ 完成 |
| **Spring Shell** | run, inspect, approve, reject, resume, systems, list | ✅ 完成 |
| **UUID 生成** | runId/approvalId/planId UUID 生成 | ✅ 完成 |
| **审批持久化** | ApprovalRequest 持久化 + 状态更新 | ✅ 完成 |
| **启动入口** | java -jar 启动 + 端口 9000 | ✅ 完成 |

### 9.2 待实现功能 🔄

| 模块 | 功能 | 优先级 | 说明 |
|------|------|--------|------|
| **Resume** | 断点恢复功能 | 中 | 已实现 checkpoint 持久化与恢复 |
| **事件日志** | JSONL 事件流 | 中 | 可观测性 |
| **指标监控** | Prometheus 集成 | 中 | 可观测性 |
| **LLM Planner** | 完整 LLM 调用 | 中 | 需要配置 OPENAI_API_KEY |
| **多步骤计划** | DAG 执行 + 依赖绑定 | 中 | 复杂任务支持 |
| **服务发现** | Nacos 集成 | 低 | 分布式环境 |
| **PostgreSQL** | 生产数据库 | 低 | 数据持久化 |

---

## 10. 配置说明

### 10.1 application.yml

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

planner:
  llm:
    enabled: ${PLANNER_LLM_ENABLED:true}
    timeout-seconds: 30
    max-retries: 2
    fallback-on-error: true
    max-steps: 10

management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus
  endpoint:
    health:
      show-details: always
```

---

## 11. 无侵入接入机制分析

### 11.1 当前实现状态

#### ✅ 已实现的能力

1. **系统注册机制**：
   - 通过 `systems_guide.yaml` 或单独的 `system.yaml` 文件注册外部系统
   - 支持关键词匹配和 LLM 增强的系统选择

2. **HTTP 执行器**：
   - `HttpSystemExecutor` 可调用外部系统的标准 HTTP 端点
   - 外部系统只需暴露 `/agent/execute` 端点即可被调用

3. **执行器注册表**：
   - `SystemExecutorRegistry` 管理所有执行器
   - 支持优先级排序和动态注册

4. **标准接入协议**：
   - 定义了统一的输入/输出格式
   - 支持多种风险等级和审批机制

#### ⚠️ 存在的不足

1. **依赖注入问题**：
   - 启动时出现多个 `SystemSelector` bean 冲突
   - 需要手动指定 `@Primary` 或使用 `@Qualifier`

2. **自动发现机制不完善**：
   - 系统注册主要依赖手动配置 YAML 文件
   - 缺少真正的自动发现机制（如注解扫描）

3. **缺少 Spring Boot 自动配置**：
   - 没有提供 `spring.factories` 或 `AutoConfiguration`
   - 无法作为依赖库被其他项目自动集成

### 11.2 与"无侵入式快速接入"目标的差距

#### 目标要求：
- **零侵入**：外部系统只需复制一个 Controller 文件，不改任何业务代码，不引入额外依赖
- **简单至上**：接入流程不超过三步，十分钟内跑通

#### 当前状态：
- **部分实现**：外部系统确实只需暴露标准 HTTP 端点，无需修改业务代码
- **流程简化不足**：仍需手动配置 YAML 文件，缺少自动化工具
- **集成复杂度**：没有提供 Spring Boot Starter，集成步骤较多

### 11.3 改进建议

要完全实现"无侵入式快速接入"，建议：

1. **实现 Spring Boot 自动配置**：
   - 创建 `META-INF/spring.factories` 文件
   - 提供自动配置类，实现 bean 的自动注册

2. **添加系统发现注解**：
   - 如 `@AgentSystem`，让外部系统通过注解自动注册
   - 支持类路径扫描自动发现

3. **提供 Spring Boot Starter**：
   - 创建 `base-agent-spring-boot-starter` 模块
   - 让外部系统只需添加依赖即可自动集成

4. **完善 CLI 工具**：
   - 提供 `init-system` 命令自动生成配置文件
   - 简化系统注册流程

---

## 12. 开发环境搭建

### 12.1 环境要求

- Java 17+
- Maven 3.6+
- Git

### 12.2 项目构建

```bash
# 克隆项目
git clone <repository-url>
cd base-agent-java

# 编译项目
mvn clean compile

# 运行测试
mvn test

# 打包项目
mvn package
```

### 12.3 启动应用

```bash
# 使用 Maven 运行
mvn spring-boot:run

# 或使用打包后的 JAR 文件
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar
```

### 12.4 配置环境变量

```bash
# 设置 OpenAI API Key（可选）
export OPENAI_API_KEY=your-api-key

# 设置 Agent API Key（可选）
export AGENT_API_KEY=your-agent-api-key

# 设置 Spring Profiles（可选）
export SPRING_PROFILES_ACTIVE=dev
```

---

## 13. 测试策略

### 13.1 测试类型

1. **单元测试**：测试单个类或方法的功能
2. **集成测试**：测试多个组件之间的交互
3. **端到端测试**：测试完整的业务流程

### 13.2 测试覆盖率要求

- 核心业务逻辑：≥ 80%
- 工具类：≥ 90%
- 配置类：≥ 70%

### 13.3 测试运行

```bash
# 运行所有测试
mvn test

# 运行特定测试类
mvn test -Dtest=SystemRegistryServiceTest

# 运行测试并生成覆盖率报告
mvn test jacoco:report
```

---

## 14. 部署指南

### 14.1 Docker 部署

```dockerfile
FROM openjdk:17-jdk-slim
WORKDIR /app
COPY target/base-agent-java-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 9000
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 14.2 Kubernetes 部署

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: base-agent-java
spec:
  replicas: 3
  selector:
    matchLabels:
      app: base-agent-java
  template:
    metadata:
      labels:
        app: base-agent-java
    spec:
      containers:
      - name: base-agent-java
        image: base-agent-java:latest
        ports:
        - containerPort: 9000
        env:
        - name: OPENAI_API_KEY
          valueFrom:
            secretKeyRef:
              name: openai-secret
              key: api-key
```

### 14.3 生产环境配置

```yaml
# application-prod.yml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/agentdb
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false

agent:
  api-key: ${AGENT_API_KEY}
  systems-dir: /etc/base-agent/systems
```

---

## 15. 监控与运维

### 15.1 健康检查

```bash
# 检查应用健康状态
curl http://localhost:9000/health

# 检查详细健康信息
curl http://localhost:9000/actuator/health
```

### 15.2 指标监控

```bash
# 获取 Prometheus 指标
curl http://localhost:9000/actuator/prometheus
```

### 15.3 日志配置

```yaml
logging:
  level:
    com.baseagent: INFO
    org.springframework.ai: WARN
  file:
    name: /var/log/base-agent-java/application.log
  pattern:
    file: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
```

---

## 16. 故障排除

### 16.1 常见问题

1. **应用启动失败**
   - 检查 Java 版本是否为 17+
   - 检查端口 9000 是否被占用
   - 检查数据库连接配置

2. **系统注册失败**
   - 检查 `systems_guide.yaml` 文件格式
   - 检查系统目录路径配置
   - 检查文件权限

3. **LLM 调用失败**
   - 检查 OpenAI API Key 配置
   - 检查网络连接
   - 检查 API 调用频率限制

### 16.2 调试技巧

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

---

## 17. 贡献指南

### 17.1 代码规范

1. 遵循 Google Java Style Guide
2. 使用 Lombok 减少样板代码
3. 编写完整的 JavaDoc 注释
4. 保持测试覆盖率 ≥ 80%

### 17.2 提交规范

```
<type>(<scope>): <subject>

<body>

<footer>
```

类型说明：
- feat: 新功能
- fix: 修复 bug
- docs: 文档更新
- style: 代码格式调整
- refactor: 代码重构
- test: 测试相关
- chore: 构建过程或辅助工具的变动

### 17.3 分支管理

- main: 主分支，用于生产环境
- develop: 开发分支，用于集成新功能
- feature/*: 功能分支，用于开发新功能
- hotfix/*: 热修复分支，用于修复生产环境 bug

---

## 18. 路线图

### 18.1 短期目标（1-3 个月）

1. 完善无侵入接入机制
2. 实现 Spring Boot 自动配置
3. 添加系统发现注解
4. 提供 Spring Boot Starter

### 18.2 中期目标（3-6 个月）

1. 实现分布式部署支持
2. 添加更多 AI 模型支持
3. 完善监控和告警机制
4. 优化性能和资源使用

### 18.3 长期目标（6-12 个月）

1. 实现多租户支持
2. 添加工作流引擎
3. 提供可视化配置界面
4. 支持更多部署环境

---

## 19. 总结

Base Agent Java 项目已经具备了实现"无侵入式快速接入"的基础架构和核心理念，但还需要进一步完善自动发现和自动配置机制。当前实现可以支持手动配置的系统接入，但距离"十分钟内跑通"的自动化目标还有差距。通过添加 Spring Boot 自动配置和系统发现机制，可以更好地实现这一目标。

项目的核心优势在于：
1. 清晰的架构设计，将执行层与决策层分离
2. 标准化的接入协议，支持多种外部系统
3. 完善的治理机制，满足企业合规需求
4. 良好的可扩展性，支持多种 AI 模型和部署环境

通过持续改进和优化，Base Agent Java 有望成为企业级 AI 代理运行时的优秀解决方案。