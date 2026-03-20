# Base Agent Java 项目介绍

## 1. 项目概述

### 1.1 项目定位

Base Agent Java 是 Python 版 Base Agent 的 Java Spring AI 升级版本，旨在打造**企业级 Agentic AI Runtime**。项目将"执行层"与"决策层"彻底分离，实现零侵入、三步接入的企业级 AI 代理运行时。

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

1. 用户通过 CLI 或 REST API 输入任务请求
2. Planner 调用 LLM 生成 `ExecutionPlan`
3. Policy Engine 检查每个步骤的风险等级：高风险 → awaiting_approval
4. Execution Engine 通过 HTTP 调用外部系统的 `/agent/execute` 端点
5. 执行结果存入数据库，事件流输出
6. 返回结果摘要

### 2.3 核心模块职责

| 模块 | 职责 | 实现方式 |
|------|------|----------|
| CLI/API | 接收用户输入，返回执行结果，提供管理接口 | Spring Shell + Spring Web |
| Planner | 将用户意图解析为结构化的 ExecutionPlan | Spring AI ChatClient |
| Policy Engine | 根据 risk_level 判断是否需要审批 | 自定义规则引擎 |
| Execution Engine | 按计划执行步骤，调用外部系统，处理结果 | Spring RestClient + SystemExecutor |
| Persistence | 存储运行记录、计划、步骤、审批事件 | Spring Data JPA + H2 |
| System Registry | 管理外部系统的注册信息 | 本地 YAML 加载 |
| Resilience | 重试、熔断、限流、超时控制 | 自定义弹性组件 |
| Selector | LLM 增强的系统选择 | 规则预筛选 + LLM 语义匹配 |

---

## 3. 技术栈

| 技术 | 说明 | 版本 |
|------|------|------|
| Java | 开发语言 | 17+ |
| Spring Boot | 核心框架 | 3.4.1 |
| Spring AI | 大模型集成 | 1.0.0-M6 |
| Spring Data JPA | 数据持久化 | - |
| H2/PostgreSQL | 数据库 | - |
| Spring Security | 安全框架 | - |
| Spring Shell | CLI 支持 | 3.2.4 |
| Lombok | 代码简化 | - |
| JaCoCo | 测试覆盖率 | 0.8.11 |

---

## 4. 核心类与核心方法

### 4.1 执行引擎 (ExecutionService)

**类职责**：核心执行服务，负责任务创建、执行、审批、恢复全流程

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `createRun(userInput)` | 创建新任务记录 | public |
| `executeRun(runId, selectedSystemId)` | 执行任务，决策是否需要审批 | public |
| `executePlan(record, system)` | 执行计划步骤 | private |
| `approve(runId, approvalId)` | 审批通过 | public |
| `reject(runId, approvalId)` | 拒绝任务 | public |
| `resume(runId)` | 恢复执行 | public |
| `listRuns(limit)` | 列出任务列表 | public |

### 4.2 系统注册服务 (SystemRegistryService)

**类职责**：管理系统清单，提供系统选择能力

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `loadSystems()` | 加载系统清单 | public |
| `getSystem(systemId)` | 获取指定系统 | public |
| `findByKeyword(keyword)` | 关键词搜索系统 | public |
| `selectSystem(userInput)` | 选择系统（规则匹配） | public |
| `selectSystemWithLLM(userInput)` | LLM 增强系统选择 | public |

### 4.3 策略服务 (PolicyService)

**类职责**：风险策略决策，判断是否需要审批

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `requiresApproval(system)` | 判断是否需要审批 | public |
| `checkOutputReview(system, output)` | 检查输出是否需要审阅 | public |
| `isHighRiskAction(action)` | 判断是否高风险操作 | public |

### 4.4 执行器 (SystemExecutor 接口)

**类职责**：定义系统执行器的统一接口

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `canExecute(systemId)` | 判断是否可以执行该系统 | public |
| `execute(context)` | 执行系统调用 | public |
| `getName()` | 获取执行器名称 | public |

**实现类**：
- `HttpExecutor`：HTTP 协议执行器
- `FileSearchExecutor`：文件搜索执行器
- `ResilientSystemExecutor`：带弹性特性的执行器装饰器

### 4.5 弹性机制

**重试策略 (RetryPolicy)**
- `ExponentialBackoffRetryPolicy`：指数退避重试

**熔断器 (CircuitBreaker)**
- `CircuitBreakerStateMachine`：状态机实现（关闭/打开/半开）

**限流器 (RateLimiter)**
- `TokenBucketRateLimiter`：令牌桶算法实现

**超时管理 (TimeoutManager)**
- `DefaultTimeoutManager`：默认超时管理

### 4.6 LLM 选择器 (SystemSelector 接口)

**类职责**：智能系统选择

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `select(request)` | 执行系统选择 | public |

**实现类**：
- `LLMSystemSelector`：LLM 语义匹配选择器
- `RuleBasedSystemSelector`：规则匹配选择器
- `CachingSystemSelector`：缓存包装器
- `CompositeSystemSelector`：组合选择器

### 4.7 计划生成器 (PlanGenerator 接口)

**类职责**：动态生成执行计划

| 方法 | 职责 | 访问级别 |
|------|------|----------|
| `generate(request)` | 生成执行计划 | public |

**实现类**：
- `LLMPlanGenerator`：LLM 计划生成器
- `SimplePlanGenerator`：简单计划生成（回退用）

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
| outcome | String | 选择结果：selected/multi_system/ambiguous/denied/no_match |
| resumeCount | int | 恢复次数 |

### 5.2 ExecutionPlan（执行计划）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| planId | String | 计划唯一标识 |
| runId | String | 关联的任务 ID |
| planJson | String | 计划 JSON 内容 |
| status | String | 状态：pending/running/completed/failed |

### 5.3 ApprovalRequest（审批请求）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 主键 |
| approvalId | String | 审批唯一标识 |
| runId | String | 关联的任务 ID |
| stepId | String | 关联的步骤 ID |
| status | String | 状态：pending/approved/rejected |

### 5.4 SystemManifest（系统清单）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | String | 系统唯一标识 |
| name | String | 系统名称 |
| description | String | 系统描述 |
| keywords | List<String> | 关键词列表 |
| endpoint | String | HTTP 端点地址 |
| riskLevel | String | 风险等级：low/medium/high |

---

## 6. 项目结构

```
base-agent-java/
├── pom.xml
├── src/main/java/com/baseagent/
│   ├── BaseAgentApplication.java    # 应用入口
│   ├── controller/                   # REST API 控制器
│   ├── service/                     # 核心业务服务
│   │   ├── ExecutionService.java    # 执行引擎
│   │   ├── SystemRegistryService.java # 系统注册
│   │   ├── PolicyService.java      # 策略引擎
│   │   ├── PlannerService.java      # 规划服务
│   │   ├── CheckpointService.java  # 检查点服务
│   │   └── EventService.java       # 事件服务
│   ├── executor/                    # 执行器实现
│   │   ├── SystemExecutor.java     # 执行器接口
│   │   ├── HttpExecutor.java       # HTTP 执行器
│   │   ├── FileSearchExecutor.java # 文件搜索执行器
│   │   └── ResilientSystemExecutor.java # 弹性执行器
│   ├── selector/                    # 系统选择器
│   ├── planner/                     # 计划生成器
│   ├── resilience/                  # 弹性机制
│   ├── model/                       # 数据模型
│   ├── repository/                  # 数据访问层
│   ├── config/                     # 配置类
│   ├── dto/                         # 数据传输对象
│   ├── exception/                   # 异常处理
│   └── shell/                       # CLI 命令
└── src/main/resources/
    ├── application.yml             # 应用配置
    └── systems/                     # 系统清单配置
```

---

## 7. API 接口

| 方法 | 路径 | 说明 | 鉴权 |
|------|------|------|------|
| POST | /run | 提交任务 | X-API-Key |
| GET | /run/{runId} | 查询任务状态 | X-API-Key |
| POST | /run/{runId}/approve | 审批通过 | X-API-Key |
| POST | /run/{runId}/reject | 拒绝任务 | X-API-Key |
| POST | /run/{runId}/resume | 恢复执行 | X-API-Key |
| GET | /runs | 列出任务 | X-API-Key |
| GET | /systems | 列出系统 | X-API-Key |
| GET | /health | 健康检查 | 无需鉴权 |

---

## 8. 开发状态

### 已完成功能

| Phase | 功能 | 状态 |
|-------|------|------|
| Phase A | 多步骤执行能力 | ✅ 完成 |
| Phase B | 事件流机制 | ✅ 完成 |
| Phase C | System Executor MVP | ✅ 完成 |
| Phase D | 增强执行器（重试/熔断/限流） | ✅ 完成 |
| Phase E | LLM 选择器与计划生成 | ✅ 完成 |

### 测试状态

- 测试数量：258 个
- 状态：全部通过
- 总体覆盖率：40%

---

*版本：v1.0 | 更新：2026-03-16*
