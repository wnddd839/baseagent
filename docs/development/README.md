# Base Agent Java 开发文档

## 文档导航

### 1. 核心文档

| 文档 | 说明 | 适用人群 |
|------|------|----------|
| [开发指南](DEVELOPMENT_GUIDE.md) | 完整的开发指南，包含架构、技术栈、实现状态等 | 开发者、架构师 |
| [快速入门](QUICK_START.md) | 快速启动和基本使用指南 | 新用户、开发者 |
| [API 参考](API_REFERENCE.md) | REST API 和 CLI 命令详细说明 | 开发者、集成者 |
| [系统接入指南](SYSTEM_INTEGRATION_GUIDE.md) | 外部系统接入详细指南 | 系统集成者 |

### 2. 项目概述

Base Agent Java 是一个企业级 **Agentic AI Runtime**，旨在将"执行层"与"决策层"彻底分离，打造零侵入、三步接入的企业级 AI 代理运行时。

#### 核心理念

| 理念 | 说明 |
|------|------|
| **零侵入** | 外部系统只需复制一个 Controller 文件，不改任何业务代码，不引入额外依赖 |
| **简单至上** | 接入流程不超过三步，十分钟内跑通 |
| **可治理** | 内置审批机制、审计日志、可中断恢复，满足企业合规需求 |
| **工程复用** | Agent 底座与业务系统完全解耦，可同时调度成百上千个异构系统 |

### 3. 技术架构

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

### 4. 快速开始

#### 4.1 环境准备

- Java 17+
- Maven 3.6+
- Git

#### 4.2 启动应用

```bash
# 克隆项目
git clone <repository-url>
cd base-agent-java

# 编译项目
mvn clean compile

# 运行测试
mvn test

# 启动应用
mvn spring-boot:run
```

#### 4.3 接入外部系统

1. **创建 Controller 文件**
   ```java
   @RestController
   @RequestMapping("/agent")
   public class AgentController {
       @PostMapping("/execute")
       public Map<String, Object> execute(@RequestBody Map<String, Object> input) {
           // 你的业务逻辑
           return Map.of("status", "success", "output", Map.of("result", "处理完成"));
       }
   }
   ```

2. **注册到 Agent**
   ```yaml
   # systems/systems_guide.yaml
   version: 1
   systems:
     - id: my_system
       name: My System
       keywords: ["业务", "处理"]
       mode: http
       endpoint: http://localhost:8080/agent/execute
   ```

3. **启动并运行**
   ```bash
   mvn spring-boot:run
   run "帮我处理业务数据"
   ```

### 5. 核心功能

#### 5.1 已完成功能 ✅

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

#### 5.2 待实现功能 🔄

| 模块 | 功能 | 优先级 | 说明 |
|------|------|--------|------|
| **Resume** | 断点恢复功能 | 中 | 已实现 checkpoint 持久化与恢复 |
| **事件日志** | JSONL 事件流 | 中 | 可观测性 |
| **指标监控** | Prometheus 集成 | 中 | 可观测性 |
| **LLM Planner** | 完整 LLM 调用 | 中 | 需要配置 OPENAI_API_KEY |
| **多步骤计划** | DAG 执行 + 依赖绑定 | 中 | 复杂任务支持 |

### 6. 无侵入接入机制分析

#### 6.1 当前实现状态

**✅ 已实现的能力：**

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

**⚠️ 存在的不足：**

1. **依赖注入问题**：
   - 启动时出现多个 `SystemSelector` bean 冲突
   - 需要手动指定 `@Primary` 或使用 `@Qualifier`

2. **自动发现机制不完善**：
   - 系统注册主要依赖手动配置 YAML 文件
   - 缺少真正的自动发现机制（如注解扫描）

3. **缺少 Spring Boot 自动配置**：
   - 没有提供 `spring.factories` 或 `AutoConfiguration`
   - 无法作为依赖库被其他项目自动集成

#### 6.2 改进建议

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

### 7. 项目结构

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

### 8. 技术栈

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

### 9. 配置说明

#### 9.1 主要配置参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| server.port | 9000 | 应用端口 |
| agent.api-key | - | API 认证密钥 |
| agent.systems-dir | ./systems | 系统清单目录 |
| spring.ai.openai.api-key | - | OpenAI API 密钥 |
| planner.llm.enabled | true | 是否启用 LLM 规划 |

#### 9.2 环境变量配置

```bash
# 设置 OpenAI API Key（可选）
export OPENAI_API_KEY=your-api-key

# 设置 Agent API Key（可选）
export AGENT_API_KEY=your-agent-api-key

# 设置 Spring Profiles（可选）
export SPRING_PROFILES_ACTIVE=dev
```

### 10. 贡献指南

#### 10.1 代码规范

1. 遵循 Google Java Style Guide
2. 使用 Lombok 减少样板代码
3. 编写完整的 JavaDoc 注释
4. 保持测试覆盖率 ≥ 80%

#### 10.2 提交规范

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

#### 10.3 分支管理

- main: 主分支，用于生产环境
- develop: 开发分支，用于集成新功能
- feature/*: 功能分支，用于开发新功能
- hotfix/*: 热修复分支，用于修复生产环境 bug

### 11. 路线图

#### 11.1 短期目标（1-3 个月）

1. 完善无侵入接入机制
2. 实现 Spring Boot 自动配置
3. 添加系统发现注解
4. 提供 Spring Boot Starter

#### 11.2 中期目标（3-6 个月）

1. 实现分布式部署支持
2. 添加更多 AI 模型支持
3. 完善监控和告警机制
4. 优化性能和资源使用

#### 11.3 长期目标（6-12 个月）

1. 实现多租户支持
2. 添加工作流引擎
3. 提供可视化配置界面
4. 支持更多部署环境

### 12. 总结

Base Agent Java 项目已经具备了实现"无侵入式快速接入"的基础架构和核心理念，但还需要进一步完善自动发现和自动配置机制。当前实现可以支持手动配置的系统接入，但距离"十分钟内跑通"的自动化目标还有差距。通过添加 Spring Boot 自动配置和系统发现机制，可以更好地实现这一目标。

项目的核心优势在于：
1. 清晰的架构设计，将执行层与决策层分离
2. 标准化的接入协议，支持多种外部系统
3. 完善的治理机制，满足企业合规需求
4. 良好的可扩展性，支持多种 AI 模型和部署环境

通过持续改进和优化，Base Agent Java 有望成为企业级 AI 代理运行时的优秀解决方案。