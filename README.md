# Base Agent Java 完整技术文档

## 1. 项目概述

### 1.1 项目背景

本项目旨在将 Python 版的 Base Agent 彻底转型为 Java Spring AI 版本，打造企业级 **Agentic AI Runtime**。

**核心理念**：将"执行层"与"决策层"彻底分离：
- **执行层**：只关心业务逻辑，暴露标准 HTTP 端点，完全不知道自己在被 Agent 调用
- **决策层**：负责意图理解、任务规划、审批流转、状态持久化、可观测性等所有复杂工程问题

### 1.2 核心哲学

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
| 框架 | 纯 Python | Spring Boot 3.4.1 |
| 生态 | 轻量，自建 | Spring 生态，丰富组件 |
| 持久化 | SQLite | H2 (开发) / PostgreSQL (生产) |
| Planner | 规则匹配 + LLM | LLM 动态规划 (Spring AI 1.0.0-M6) |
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
        Executor --> Persistence[(H2/PostgreSQL)]
        Executor --> Events[Event Stream]
        Executor --> HTTP[HTTP/MCP Client]
    end

    subgraph "外部系统群"
        HTTP --> Sys1[Spring Boot App<br/>/agent/execute]
        HTTP --> Sys2[Python Flask App<br/>/agent/execute]
        HTTP --> Sys3[Node.js Express<br/>/agent/execute]
        HTTP --> Sys4[MCP Server<br/>tools/call]
    end
```

### 2.2 数据流向

1. 用户通过 CLI 输入 `run "帮我处理今天的业务数据"`
2. CLI 将请求转发给 Planner
3. Planner 调用 LLM 生成 `ExecutionPlan`
4. Policy Engine 检查每个步骤的风险等级：高风险 → awaiting_approval
5. Execution Engine 通过 HTTP/MCP 调用外部系统
6. 执行结果存入数据库，事件流输出
7. CLI 输出结果摘要

### 2.3 核心模块职责

| 模块 | 职责 | 实现方式 |
|------|------|----------|
| CLI/API | 接收用户输入，返回执行结果，提供管理接口 | Spring Shell + Spring Web |
| Planner | 将用户意图解析为结构化的 ExecutionPlan | Spring AI ChatClient |
| Policy Engine | 根据 risk_level 判断是否需要审批 | 自定义规则引擎 |
| Execution Engine | 按计划执行步骤，调用外部系统，处理结果 | HTTP/MCP 双模式 |
| Persistence | 存储运行记录、计划、步骤、审批事件 | Spring Data JPA + H2/PostgreSQL |
| System Registry | 管理外部系统的注册信息 | DB 优先 + YAML 冷启动导入 |
| Selector | LLM 增强的系统选择器 | 复合策略（规则→LLM→缓存） |
| Resilience | 弹性能力（重试、断路器、限流、超时） | 自定义实现 |
| MCP Client | MCP 协议客户端 | JSON-RPC 2.0 over HTTP |

### 2.4 执行模式路由

全局执行模式配置：`agent.execution.mode`（默认 `http`）。

- `http`：走现有 HTTP 执行链路
- `mcp`：优先走 MCP（HTTP JSON-RPC，`tools/call`）
- `hybrid`：先 MCP，失败后自动回退 HTTP

---

## 3. 技术栈选型

| 类别 | 技术 | 说明 |
|------|------|------|
| 开发语言 | Java 17+ | 利用现代 Java 特性，兼容 Spring Boot 3.x |
| 核心框架 | Spring Boot 3.4.1 | 提供依赖注入、配置管理、Web 服务等基础能力 |
| AI 集成 | Spring AI 1.0.0-M6 | 统一调用大模型（支持 OpenAI、通义、Ollama 等） |
| 规划与工具 | Spring AI ChatClient | 调用 LLM 生成结构化计划 |
| 持久化 | Spring Data JPA + H2/PostgreSQL | 存储运行记录、计划、步骤、事件 |
| HTTP 客户端 | Spring RestClient | 同步调用外部系统端点 |
| MCP 客户端 | 自研 HttpJsonRpcMcpClient | JSON-RPC 2.0 over HTTP |
| CLI 框架 | Spring Shell 3.2.4 | 提供命令行交互 |
| 审批接口 | Spring Web | 提供 REST API |
| 数据库迁移 | Flyway | 版本化数据库迁移 |
| 弹性框架 | 自研 Resilience 模块 | 重试、断路器、限流、超时 |
| 监控 | Micrometer + Prometheus | 指标暴露（依赖已引入，埋点待完善） |

---

## 4. 项目结构

```
base-agent-java/
├── pom.xml                              # Maven 配置
├── docker-compose.yml                   # Docker 编排
├── Dockerfile                           # Docker 镜像构建
├── config/
│   └── application-prod.yml             # 生产环境配置
├── systems/
│   └── systems_guide.yaml               # 系统清单配置（冷启动导入）
├── docs/
│   ├── dev/
│   │   ├── PRODUCTION_EVOLUTION_2026.md # 生产演进主路线
│   │   ├── NEXT_PLAN.md                 # 近期迭代计划
│   │   ├── IMPLEMENTATION_BACKLOG_2026.md # 任务清单
│   │   └── TECHNICAL_DEBT.md            # 技术债务记录
│   └── development/
│       ├── API_REFERENCE.md             # API 参考
│       ├── SYSTEM_INTEGRATION_GUIDE.md  # 系统接入指南
│       └── QUICK_START.md               # 快速开始
├── scripts/
│   └── init-db.sql                      # 数据库初始化脚本
└── src/
    ├── main/
    │   ├── java/com/baseagent/
    │   │   ├── BaseAgentApplication.java          # 应用入口
    │   │   ├── config/
    │   │   │   ├── AgentProperties.java           # 配置属性
    │   │   │   ├── SecurityConfig.java            # 安全配置（API Key）
    │   │   │   ├── GlobalExceptionHandler.java    # 全局异常处理
    │   │   │   ├── JacksonConfig.java             # Jackson 配置
    │   │   │   ├── PlannerConfig.java             # 规划器配置
    │   │   │   ├── PromptTemplates.java           # Prompt 模板
    │   │   │   ├── FileSearchConfig.java          # 文件搜索配置
    │   │   │   └── EnhancedServicesConfig.java    # 增强服务配置
    │   │   ├── controller/
    │   │   │   ├── AgentController.java           # REST API（/run, /approve 等）
    │   │   │   ├── SystemRegistrationController.java # 系统注册 API（/systems）
    │   │   │   ├── CapabilitiesController.java    # 能力自描述 API（/capabilities）
    │   │   │   └── EnhancedAgentController.java   # 增强控制器
    │   │   ├── shell/
    │   │   │   └── AgentShellCommands.java        # Spring Shell CLI 命令
    │   │   ├── service/
    │   │   │   ├── ExecutionService.java          # 执行引擎服务
    │   │   │   ├── SystemRegistryService.java     # 系统注册服务（DB+缓存）
    │   │   │   ├── PlannerService.java            # LLM 规划服务
    │   │   │   ├── PolicyService.java             # 策略引擎服务
    │   │   │   ├── CapabilitiesService.java       # 能力自描述服务
    │   │   │   ├── CheckpointService.java         # 检查点服务
    │   │   │   ├── EventService.java              # 事件服务
    │   │   │   ├── RefactoredAgentService.java    # 重构后的 Agent 服务
    │   │   │   ├── EnhancedExecutionService.java  # 增强执行服务
    │   │   │   ├── EnhancedPlannerService.java    # 增强规划服务
    │   │   │   └── EnhancedPolicyService.java     # 增强策略服务
    │   │   ├── repository/
    │   │   │   ├── RunRepository.java             # 运行记录仓储
    │   │   │   ├── PlanRepository.java            # 执行计划仓储
    │   │   │   ├── ApprovalRepository.java        # 审批请求仓储
    │   │   │   ├── CheckpointRepository.java      # 检查点仓储
    │   │   │   ├── ExecutionEventRepository.java  # 执行事件仓储
    │   │   │   └── SystemManifestRepository.java  # 系统清单仓储
    │   │   ├── model/
    │   │   │   ├── RunRecord.java                 # 任务记录实体
    │   │   │   ├── ExecutionPlan.java             # 执行计划实体
    │   │   │   ├── PlanStep.java                  # 计划步骤
    │   │   │   ├── ApprovalRequest.java           # 审批请求实体
    │   │   │   ├── SystemManifest.java            # 系统清单
    │   │   │   ├── SystemManifestEntity.java      # 系统清单 JPA 实体
    │   │   │   ├── InputBinding.java              # 输入绑定
    │   │   │   ├── Checkpoint.java                # 检查点
    │   │   │   ├── ExecutionEvent.java            # 执行事件
    │   │   │   ├── SystemExecutionContext.java    # 系统执行上下文
    │   │   │   └── SystemExecutionResult.java     # 系统执行结果
    │   │   ├── dto/
    │   │   │   ├── RunRequest.java                # 运行请求 DTO
    │   │   │   ├── RunResponse.java               # 运行响应 DTO
    │   │   │   ├── CreateSystemRequest.java       # 创建系统请求 DTO
    │   │   │   ├── UpdateSystemRequest.java       # 更新系统请求 DTO
    │   │   │   ├── SystemResponse.java            # 系统响应 DTO
    │   │   │   └── CapabilityResponse.java        # 能力响应 DTO
    │   │   ├── executor/
    │   │   │   ├── SystemExecutor.java            # 系统执行器接口
    │   │   │   ├── AbstractSystemExecutor.java    # 抽象执行器基类
    │   │   │   ├── HttpExecutor.java              # HTTP 执行器
    │   │   │   ├── HttpSystemExecutor.java        # HTTP 系统执行器
    │   │   │   ├── FileSearchExecutor.java        # 文件搜索执行器
    │   │   │   └── SystemExecutorRegistry.java    # 执行器注册表
    │   │   ├── mcp/
    │   │   │   ├── McpClient.java                 # MCP 客户端接口
    │   │   │   └── HttpJsonRpcMcpClient.java      # HTTP JSON-RPC MCP 客户端
    │   │   ├── selector/
    │   │   │   ├── SystemSelector.java            # 系统选择器接口
    │   │   │   ├── dto/
    │   │   │   │   ├── SelectorRequest.java       # 选择请求 DTO
    │   │   │   │   └── SelectorResponse.java      # 选择响应 DTO
    │   │   │   ├── impl/
    │   │   │   │   ├── LLMSystemSelector.java     # LLM 选择器
    │   │   │   │   ├── RuleBasedSystemSelector.java # 规则选择器
    │   │   │   │   ├── CachingSystemSelector.java # 缓存选择器
    │   │   │   │   └── CompositeSystemSelector.java # 复合选择器
    │   │   │   └── config/
    │   │   │       └── SelectorConfig.java        # 选择器配置
    │   │   ├── planner/
    │   │   │   ├── PlanGenerator.java             # 计划生成器接口
    │   │   │   ├── LLMPlanGenerator.java          # LLM 计划生成器
    │   │   │   ├── SimplePlanGenerator.java       # 简单计划生成器
    │   │   │   ├── DependencyAnalyzer.java        # 依赖分析器
    │   │   │   ├── PlanOptimizer.java             # 计划优化器
    │   │   │   ├── PlanGenerationRequest.java     # 计划生成请求
    │   │   │   ├── PlanGenerationResponse.java    # 计划生成响应
    │   │   │   └── PlanGeneratorConfig.java       # 计划生成器配置
    │   │   ├── resilience/
    │   │   │   ├── ResilientSystemExecutor.java   # 弹性系统执行器
    │   │   │   ├── config/
    │   │   │   │   ├── ResilienceConfig.java      # 弹性配置
    │   │   │   │   └── ResilienceProperties.java  # 弹性属性
    │   │   │   ├── retry/
    │   │   │   │   ├── RetryPolicy.java           # 重试策略接口
    │   │   │   │   ├── RetryContext.java          # 重试上下文
    │   │   │   │   └── ExponentialBackoffRetryPolicy.java # 指数退避重试
    │   │   │   ├── circuitbreaker/
    │   │   │   │   ├── CircuitBreaker.java        # 断路器接口
    │   │   │   │   ├── CircuitBreakerState.java   # 断路器状态
    │   │   │   │   └── CircuitBreakerStateMachine.java # 断路器状态机
    │   │   │   ├── ratelimiter/
    │   │   │   │   ├── RateLimiter.java           # 限流器接口
    │   │   │   │   └── TokenBucketRateLimiter.java # 令牌桶限流器
    │   │   │   ├── timeout/
    │   │   │   │   ├── TimeoutManager.java        # 超时管理器接口
    │   │   │   │   └── DefaultTimeoutManager.java # 默认超时管理器
    │   │   │   └── event/
    │   │   │       ├── ResilienceEvent.java       # 弹性事件
    │   │   │       └── ResilienceEventListener.java # 弹性事件监听器
    │   │   └── exception/
    │   │       ├── BaseAgentException.java        # 基础异常
    │   │       ├── RunNotFoundException.java      # 运行未找到
    │   │       ├── SystemNotFoundException.java   # 系统未找到
    │   │       ├── PlanNotFoundException.java     # 计划未找到
    │   │       ├── ApprovalException.java         # 审批异常
    │   │       ├── ExecutionException.java        # 执行异常
    │   │       └── InvalidStateException.java     # 无效状态异常
    │   └── resources/
    │       ├── application.yml                    # 主配置
    │       ├── application-postgres.yml           # PostgreSQL 配置
    │       ├── db/migration/
    │       │   └── V1__init_system_manifest.sql   # Flyway 迁移脚本
    │       └── systems/
    │           └── systems_guide.yaml             # 系统清单配置
    └── test/
        └── java/com/baseagent/                    # 测试代码（32 个文件）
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
| mode | String | 执行模式：json_file/http/mcp |
| endpoint | String | HTTP 端点地址 |
| inputSchema | Object | 输入 JSON Schema |
| outputSchema | Object | 输出 JSON Schema |
| riskLevel | String | 风险等级：low/medium/high |
| outputReviewRequired | boolean | 是否需要输出审阅 |

---

## 6. API 设计

### 6.1 REST API

| 方法 | 路径 | 说明 | 鉴权 |
|------|------|------|------|
| POST | /run | 提交任务 | X-API-Key |
| GET | /run/{runId} | 查询任务状态 | X-API-Key |
| POST | /run/{runId}/approve | 审批通过 | X-API-Key |
| POST | /run/{runId}/reject | 拒绝任务 | X-API-Key |
| POST | /run/{runId}/resume | 恢复执行 | X-API-Key |
| GET | /runs | 任务列表 | X-API-Key |
| GET | /systems | 系统列表 | X-API-Key |
| POST | /systems | 动态注册系统 | X-API-Key |
| PUT | /systems/{id} | 动态更新系统 | X-API-Key |
| DELETE | /systems/{id} | 动态删除系统 | X-API-Key |
| GET | /capabilities | 能力自描述（支持 systemId 过滤） | X-API-Key |
| GET | /health | 健康检查 | 免鉴权 |

### 6.2 全局异常状态码映射

| 异常类型 | HTTP 状态码 |
|---------|------------|
| MethodArgumentNotValidException / BindException / ConstraintViolationException | 400 |
| IllegalArgumentException | 400 |
| RunNotFoundException / SystemNotFoundException / PlanNotFoundException | 404 |
| InvalidStateException | 409 |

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
# 方式一：通过 API 动态注册
curl -X POST http://localhost:9000/systems \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -d '{
    "id": "my_app",
    "name": "我的应用",
    "description": "处理业务数据",
    "keywords": ["数据", "处理"],
    "endpoint": "http://localhost:8080/agent/execute",
    "riskLevel": "low"
  }'

# 方式二：通过系统清单文件注册（冷启动导入）
# 编辑 systems/systems_guide.yaml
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
| **项目结构** | Maven 项目 + Spring Boot 3.4.1 + 94 个源文件 | ✅ 完成 |
| **数据模型** | RunRecord, ExecutionPlan, PlanStep, ApprovalRequest, SystemManifest, Checkpoint, ExecutionEvent | ✅ 完成 |
| **Repository** | 6 个 JPA Repository | ✅ 完成 |
| **System Registry** | DB 优先加载 + YAML 冷启动导入 + 动态 CRUD（POST/PUT/DELETE） | ✅ 完成 |
| **Planner** | LLM 规划 (Spring AI) + Fallback 简单规划 + 依赖分析 + 计划优化 | ✅ 完成 |
| **Policy Engine** | risk_level 审批判断 | ✅ 完成 |
| **Execution Engine** | HTTP/MCP 双模式执行 + 检查点 + 事件流 | ✅ 完成 |
| **MCP Client** | HttpJsonRpcMcpClient（tools/list, tools/call） | ✅ 完成 |
| **System Selector** | LLM 增强选择器 + 规则选择器 + 缓存选择器 + 复合选择器 | ✅ 完成 |
| **REST API** | /run, /run/{id}, /approve, /reject, /resume, /systems CRUD, /capabilities | ✅ 完成 |
| **Spring Shell** | run, inspect, approve, reject, resume, systems, list | ✅ 完成 |
| **UUID 生成** | runId/approvalId/planId UUID 生成 | ✅ 完成 |
| **审批持久化** | ApprovalRequest 持久化 + 状态更新 | ✅ 完成 |
| **弹性能力** | 重试（指数退避）+ 断路器 + 限流（令牌桶）+ 超时管理 | ✅ 完成 |
| **异常处理** | 自定义异常体系 + GlobalExceptionHandler | ✅ 完成 |
| **数据库迁移** | Flyway V1 系统清单表 | ✅ 完成 |
| **启动入口** | java -jar 启动 + 端口 9000 | ✅ 完成 |

### 9.2 待实现功能 🔄

| 模块 | 功能 | 优先级 | 说明 |
|------|------|--------|------|
| **测试覆盖率** | 从 40% 提升到 80% | **P0** | JaCoCo 配置已设 80%，但实际仅 40% |
| **Prometheus 埋点** | 任务成功率、延迟、LLM 错误率 | **P0** | 依赖已引入，待埋点 |
| **JSON 结构化日志** | Logback JSON + MDC（runId/stepId/traceId） | **P0** | 待配置 |
| **JWT 认证** | 升级 API Key → JWT/OAuth2 | **P0** | 当前仅 API Key |
| **RBAC 权限** | ROLE_ADMIN, ROLE_APPROVER | **P0** | 待实现 |
| **PostgreSQL 生产验证** | 连接池、迁移脚本验证 | **P1** | 配置文件已就绪 |
| **分布式追踪** | Micrometer Tracing + Zipkin/OTLP | **P1** | 待配置 |
| **MCP 示例工程** | Java/Python/Node 最小示例 | **P1** | 待创建 |
| **DAG 执行** | dependsOn + 并行执行 | **P2** | PlanStep 需扩展字段 |
| **RAG** | pgvector + 检索增强规划 | **P2** | 待集成 |

---

## 10. 配置说明

### 10.1 环境变量

| 变量 | 说明 | 默认值 |
|------|------|--------|
| OPENAI_API_KEY | OpenAI API Key | - |
| OPENAI_BASE_URL | API 端点 | https://api.openai.com |
| OPENAI_MODEL | 模型名称 | gpt-4o-mini |
| AGENT_API_KEY | 内网 API Key | - |
| AGENT_EXECUTION_MODE | 执行模式 | http |
| PLANNER_LLM_ENABLED | 启用 LLM 规划 | true |
| SELECTOR_SEMANTIC_ENABLED | 启用语义选择 | true |
| SPRING_PROFILES_ACTIVE | Spring Profile | dev |

### 10.2 生产部署

```bash
# 构建
mvn clean package -DskipTests

# 运行（开发环境）
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar

# 运行（生产环境）
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar \
  --spring.profiles.active=prod \
  --spring.datasource.url=jdbc:postgresql://localhost:5432/agentdb \
  --OPENAI_API_KEY=sk-xxx \
  --AGENT_API_KEY=your-secret-key
```

---

## 11. 生产演进路线（2026）

### P0（必须）- 核心功能收敛
- [x] 动态系统注册与发现（API + 数据库持久化）
- [x] MCP 协议集成（MCP Client / tools/list / tools/call）
- [x] 能力自描述接口（`GET /capabilities`）
- [ ] 测试覆盖率提升至 80%
- [ ] PostgreSQL + Flyway 生产验证

### P1（推荐）- 生产级治理
- [ ] 可观测性增强（Prometheus 指标 + JSON 日志 + Trace）
- [ ] 安全加固（JWT/OAuth2、RBAC、HTTPS）
- [x] 容错与弹性（重试、断路器、步骤级错误策略）✅ 部分完成

### P2（可选）- 高级能力
- [ ] 多步骤 DAG 执行（依赖、并行、条件分支）
- [ ] 向量存储与 RAG（pgvector + 检索增强）

详见：[docs/dev/PRODUCTION_EVOLUTION_2026.md](docs/dev/PRODUCTION_EVOLUTION_2026.md)

---

## 12. 测试与验证

### 12.1 测试统计

| 指标 | 当前值 | 目标值 |
|------|--------|--------|
| 测试文件数 | 41 个 | - |
| 测试用例数 | ~491 个 | - |
| JaCoCo 覆盖率 | 52% | 80% |

### 12.2 运行测试

```bash
# 运行全部测试
mvn test

# 运行指定测试类
mvn -Dtest=ExecutionServiceTest test

# 生成覆盖率报告
mvn jacoco:report
# 报告位置: target/site/jacoco/index.html
```

### 12.3 验证命令

```bash
# 健康检查
curl http://localhost:9000/health

# 提交任务
curl -X POST http://localhost:9000/run \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -d "{\"prompt\":\"test\"}"

# 查看系统列表
curl http://localhost:9000/systems \
  -H "X-API-Key: your-api-key"

# 查看能力列表
curl http://localhost:9000/capabilities \
  -H "X-API-Key: your-api-key"
```

---

## 13. 相关文档

| 文档 | 说明 |
|------|------|
| [docs/dev/PRODUCTION_EVOLUTION_2026.md](docs/dev/PRODUCTION_EVOLUTION_2026.md) | 生产环境演进主路线（P0/P1/P2） |
| [docs/dev/NEXT_PLAN.md](docs/dev/NEXT_PLAN.md) | 近期迭代计划（8 周） |
| [docs/dev/IMPLEMENTATION_BACKLOG_2026.md](docs/dev/IMPLEMENTATION_BACKLOG_2026.md) | 任务编号化开发清单（可直接排期） |
| [docs/dev/TECHNICAL_DEBT.md](docs/dev/TECHNICAL_DEBT.md) | 技术债务与修复记录 |
| [docs/development/API_REFERENCE.md](docs/development/API_REFERENCE.md) | API 参考文档 |
| [docs/development/SYSTEM_INTEGRATION_GUIDE.md](docs/development/SYSTEM_INTEGRATION_GUIDE.md) | 系统接入指南 |

---

## 14. 总结

Base Agent Java 项目是 Python 版本的全面重构，采用 Spring Boot 3.4.1 + Spring AI 1.0.0-M6 技术栈，实现企业级 Agentic AI Runtime。

**核心理念保持不变**：
- 零侵入接入（三步接入）
- 决策与执行分离
- 可治理（审批、审计）
- 工程复用

**当前状态**（2026-03-18）：
- ✅ 核心框架搭建完成（94 个源文件）
- ✅ 动态系统注册（DB + API）已落地
- ✅ MCP 协议客户端已实现
- ✅ 能力自描述接口已实现
- ✅ LLM 规划器与选择器已实现
- ✅ 弹性能力（重试、断路器、限流、超时）已实现
- ✅ 空指针修复（4 处 NPE 风险已修复）
- ✅ 代码规范（字段注入改为构造器注入）
- ✅ 测试用例 491 个，覆盖率 52%（目标 80%）
- 🔄 可观测性、安全、DAG 执行待完善

**下一步**：
1. P0-A：测试覆盖率 52% → 65%（service/model 包）
2. P0-B：可观测性三件套（Prometheus + JSON日志 + Tracing）
3. P0-C：安全升级（JWT + RBAC）
4. P1：PostgreSQL 生产验证 + MCP 示例工程

---

## 15. 修复记录

| 日期 | 问题 | 修复内容 |
|------|------|----------|
| 2026-03-18 | 空指针风险（executorRegistry, mcpClient） | 添加 null 检查和防御性编程 |
| 2026-03-18 | selectSystem() 返回 null | 改为返回 Optional<SystemManifest> |
| 2026-03-18 | PlannerService 类型转换不安全 | 添加 safeGetString/safeGetMap 辅助方法 |
| 2026-03-18 | ExecutionService 字段注入 | 改为构造器注入 @RequiredArgsConstructor |
| 2026-03-18 | PlannerService 抛出 RuntimeException | 改为 ExecutionException 自定义异常 |
| 2026-03-18 | 测试覆盖率不足 | 新增 63 个测试用例，覆盖率 40% → 52% |
| 2026-03-17 | 系统注册仅支持静态 YAML | 新增 `system_manifest` 持久化与 `/systems` 动态 CRUD（POST/PUT/DELETE） |
| 2026-03-17 | 缺少能力自描述接口 | 新增 `GET /capabilities`，支持 `systemId` 过滤 |
| 2026-03-16 | SystemSelector 多实现注入冲突 | 改为注入 `CompositeSystemSelector`，添加 `@Lazy` |
| 2026-03-16 | selectorSystemPrompt 模板语法错误 | 移除 JSON 花括号示例，改为字段清单描述 |
| 2026-03-15 | 错误信息泄露内部状态 | 创建自定义异常体系 + GlobalExceptionHandler |
| 2026-03-15 | 空指针风险（keywords, selectSystem） | 添加 null 检查和防御性编程 |
| 2026-03-14 | 缺少 LLM 系统选择器 | 实现 CompositeSystemSelector（规则→LLM→缓存） |
| 2026-03-14 | 缺少动态计划生成 | 实现 LLMPlanGenerator + 依赖分析 + 计划优化 |
| 2026-03-13 | 审批功能不完整 | 实现 `/run/{runId}/reject` 端点，审批状态持久化 |
| 2026-03-13 | runId 格式不唯一 | 改用 UUID 生成 runId/approvalId/planId |
| 2026-03-13 | 稳定性与安全加固 | 修复 checkpoint 查询、HTTP 超时/失败处理、API Key 鉴权 |

---

*文档版本：v2.1*
*最后更新：2026-03-18*
*源文件统计：94 个主代码文件 + 41 个测试文件*
