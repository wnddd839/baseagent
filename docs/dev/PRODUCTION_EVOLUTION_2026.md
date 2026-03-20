# Base Agent Java 生产环境演进技术清单（2026）

## 1. 目标与范围

本清单用于将当前 Base Agent Java 从"可运行原型"升级到"企业级生产运行时”，重点对齐以下能力：

1. MCP 协议与动态能力发现
2. 动态系统注册与数据库持久化
3. 能力自描述接口与 Schema 治理
4. 可观测性、安全、弹性与生产级运维

---

## 2. 现状 vs 目标（对齐矩阵）

| 能力领域 | 当前实现 | 目标实现 | 优先级 | 状态 |
|----------|----------|----------|--------|------|
| 系统注册与发现 | ✅ 动态 CRUD API + DB 持久化 | 动态 CRUD API + DB 持久化 + 可选服务发现 | P0 | ✅ 已完成 |
| 对外协议 | ✅ MCP（JSON-RPC 2.0 over HTTP） | MCP（JSON-RPC 2.0 over HTTP/SSE） | P0 | ✅ 基础完成 |
| 能力自描述 | ✅ `GET /capabilities` 完整工具与 Schema | `GET /capabilities` 完整工具与 Schema | P0 | ✅ 已完成 |
| 持久化 | H2 内存库 + Flyway 迁移脚本 | PostgreSQL + Flyway + 连接池治理 | P0 | 🔄 配置就绪，待验证 |
| 可观测性 | 基础日志 + Prometheus 依赖已引入 | Metrics + JSON 日志 + Trace | P1 | ❌ 待实现 |
| 安全 | API Key 鉴权 | OAuth2/JWT + RBAC + HTTPS + 敏感字段保护 | P1 | 🔄 部分完成 |
| 弹性与容错 | ✅ 重试 + 断路器 + 限流 + 超时 | 重试 + 断路器 + 步骤级错误策略 | P1 | ✅ 核心完成 |
| DAG 执行 | 线性步骤 | 依赖解析 + 并行 + 条件分支 | P2 | ❌ 未开始 |
| RAG | 未支持 | pgvector + 检索增强规划 | P2 | ❌ 未开始 |
| 测试覆盖率 | ~40%（428 个测试用例） | 80%+ | P0 | 🔄 需提升 |

---

## 3. 里程碑计划（8 周）

### 里程碑 M1（第 1-2 周）：持久化升级 + 动态系统注册（P0）

**交付物**
- ✅ `system_manifest` 表与 JPA 仓储
- ✅ `POST /systems`、`PUT /systems/{id}`、`DELETE /systems/{id}`
- ✅ 启动加载由 YAML 优先切换为 DB 优先（保留 YAML 导入能力）
- ✅ Flyway V1 迁移脚本
- ✅ SystemRegistryService 双写模型

**验收标准**
- ✅ 系统注册/更新/删除不重启即可生效
- ✅ 单元与集成测试覆盖注册流程
- ✅ 回归测试不影响 `/run` 主流程

**状态：✅ 已完成**

---

### 里程碑 M2（第 3-4 周）：MCP 协议集成 + 能力自描述（P0）

**交付物**
- ✅ `McpClient` 接口 + `HttpJsonRpcMcpClient` 实现
- ✅ `tools/list` 和 `tools/call` 支持
- ✅ `GET /capabilities`（支持按 `systemId` 过滤）
- ✅ 执行模式路由：`agent.execution.mode=http|mcp|hybrid`
- ✅ CapabilitiesService 能力聚合

**验收标准**
- ✅ MCP 客户端可成功调用 `tools/list`
- ✅ 能力清单可实时反映 MCP 端工具变化
- 🔄 MCP 示例工程待创建（Java/Python/Node）
- 🔄 长耗时任务 SSE 流式返回待实现

**状态：✅ 核心完成，示例工程待补充**

---

### 里程碑 M3（第 5-6 周）：可观测性 + 安全 + 弹性（P1）

**交付物**
- ✅ 弹性模块：重试（指数退避）+ 断路器 + 限流（令牌桶）+ 超时管理
- ✅ ResilientSystemExecutor 弹性执行器
- ✅ 弹性事件监听与日志
- ❌ 指标：任务总量、成功率、延迟、审批等待时长、LLM 调用错误率（依赖已引入，埋点未做）
- ❌ 日志：JSON 结构化 + MDC（`runId`, `stepId`, `userId`）
- ❌ 安全：JWT 认证 + 角色鉴权（审批类接口）

**验收标准**
- ✅ 外部系统故障时任务可按策略恢复/跳过/失败
- ❌ `/actuator/prometheus` 可用，Grafana 可视化可接入
- ❌ 审批接口仅 `ROLE_APPROVER` 可调用

**状态：✅ 弹性完成，可观测性和安全待实现**

---

### 里程碑 M4（第 7-8 周）：DAG 执行与长期能力扩展（P2）

**交付物**
- ❌ `PlanStep.dependsOn` + DAG 拓扑执行
- ❌ 并行执行与步骤级上下文传递
- ❌ pgvector PoC（可选）
- ✅ 依赖分析器（DependencyAnalyzer）
- ✅ 计划优化器（PlanOptimizer）

**验收标准**
- ❌ DAG 计划可正确拓扑排序与并行执行
- ❌ 复杂任务吞吐与延迟优于线性执行基线

**状态：❌ 未开始（预研组件已完成）**

---

## 4. 当前进度总结

```
整体进度: ██████████░░░░░░░░░░ ~50%

P0 核心:   ████████████████░░░░ ~85%
  - 动态系统注册     ✅ 完成
  - MCP 协议客户端   ✅ 完成
  - 能力自描述       ✅ 完成
  - 测试覆盖率       🔄 40% → 80%
  - PostgreSQL       🔄 配置就绪

P1 治理:   ██████░░░░░░░░░░░░░░ ~30%
  - 弹性能力         ✅ 完成
  - 可观测性         ❌ 未开始
  - 安全升级         🔄 部分完成

P2 高级:   ░░░░░░░░░░░░░░░░░░░░ ~5%
  - DAG 执行         ❌ 未开始
  - RAG              ❌ 未开始
```

---

## 5. 已实现模块清单（94 个源文件）

### 5.1 核心模块

| 包路径 | 文件数 | 说明 |
|--------|--------|------|
| `config/` | 8 | 配置类（AgentProperties, SecurityConfig, GlobalExceptionHandler 等） |
| `controller/` | 4 | REST 控制器（AgentController, SystemRegistrationController, CapabilitiesController, EnhancedAgentController） |
| `service/` | 11 | 服务层（ExecutionService, SystemRegistryService, PlannerService, PolicyService, CapabilitiesService 等） |
| `repository/` | 6 | JPA 仓储（RunRepository, PlanRepository, ApprovalRepository, CheckpointRepository, ExecutionEventRepository, SystemManifestRepository） |
| `model/` | 10 | 数据模型（RunRecord, ExecutionPlan, PlanStep, ApprovalRequest, SystemManifest, SystemManifestEntity, Checkpoint, ExecutionEvent 等） |
| `dto/` | 6 | DTO（RunRequest, RunResponse, CreateSystemRequest, UpdateSystemRequest, SystemResponse, CapabilityResponse） |
| `shell/` | 1 | Spring Shell CLI 命令 |

### 5.2 执行模块

| 包路径 | 文件数 | 说明 |
|--------|--------|------|
| `executor/` | 6 | 执行器（SystemExecutor, AbstractSystemExecutor, HttpExecutor, HttpSystemExecutor, FileSearchExecutor, SystemExecutorRegistry） |
| `mcp/` | 2 | MCP 客户端（McpClient 接口, HttpJsonRpcMcpClient 实现） |

### 5.3 智能模块

| 包路径 | 文件数 | 说明 |
|--------|--------|------|
| `selector/` | 8 | 系统选择器（SystemSelector 接口, LLMSystemSelector, RuleBasedSystemSelector, CachingSystemSelector, CompositeSystemSelector, SelectorRequest, SelectorResponse, SelectorConfig） |
| `planner/` | 8 | 计划生成器（PlanGenerator 接口, LLMPlanGenerator, SimplePlanGenerator, DependencyAnalyzer, PlanOptimizer, PlanGenerationRequest, PlanGenerationResponse, PlanGeneratorConfig） |

### 5.4 弹性模块

| 包路径 | 文件数 | 说明 |
|--------|--------|------|
| `resilience/` | 12 | 弹性能力（ResilientSystemExecutor, ResilienceConfig, ResilienceProperties, RetryPolicy, RetryContext, ExponentialBackoffRetryPolicy, CircuitBreaker, CircuitBreakerState, CircuitBreakerStateMachine, RateLimiter, TokenBucketRateLimiter, TimeoutManager, DefaultTimeoutManager, ResilienceEvent, ResilienceEventListener） |

### 5.5 异常模块

| 包路径 | 文件数 | 说明 |
|--------|--------|------|
| `exception/` | 7 | 自定义异常（BaseAgentException, RunNotFoundException, SystemNotFoundException, PlanNotFoundException, ApprovalException, ExecutionException, InvalidStateException） |

---

## 6. 架构演进原则

1. **先兼容后替换**：保留现有 HTTP 执行路径作为 MCP 回退机制。
2. **先存量收敛再能力扩展**：优先做 P0 的一致性和可运维性，再推进 P1/P2。
3. **Schema 优先**：所有外部能力通过标准 JSON Schema 描述与校验。
4. **可观测性前置**：新能力默认要求 metrics + log + trace。
5. **安全默认开启**：生产配置默认 JWT 与 TLS，不允许裸奔。

---

## 7. 风险与缓解

| 风险 | 说明 | 缓解策略 |
|------|------|----------|
| 测试覆盖率不足 | 当前仅 40%，JaCoCo 配置要求 80% | 优先补充核心服务的单元测试和集成测试 |
| 可观测性缺失 | 无指标、无结构化日志、无追踪 | 在安全改造之前先完成可观测性三件套 |
| 安全改造影响联调 | JWT/角色导致历史调用失败 | 先灰度环境启用，再全量切换 |
| PostgreSQL 切换风险 | 数据结构变更影响存量逻辑 | Flyway 版本化迁移 + 回滚脚本 |
| MCP 接入复杂度 | 外部系统改造成本不一 | 提供包装层与示例模板，支持 HTTP 回退 |

---

## 8. 完成定义（Definition of Done）

每个改进项完成必须满足：

1. 有代码与配置变更
2. 有自动化测试（单元/集成）
3. 有文档更新（接口、配置、示例）
4. 有可观测性埋点（至少日志 + 指标）
5. 有回滚或降级方案

---

## 9. 文档联动

- 本文档：生产演进总路线（唯一主计划）
- `README.md`：对外能力现状与路线概览
- `docs/dev/NEXT_PLAN.md`：执行层面的近期任务与周计划
- `docs/dev/IMPLEMENTATION_BACKLOG_2026.md`：任务编号化开发清单
- `docs/dev/TECHNICAL_DEBT.md`：已修复项与遗留问题跟踪

---

## 10. 下一步优先行动

### 立即行动（本周）

1. **测试覆盖率提升** - 从 40% 补到 80%
   - 优先补充：ExecutionService, SystemRegistryService, CapabilitiesService
   - 目标：核心服务单测覆盖率达 80%+

2. **可观测性三件套**
   - Prometheus 指标埋点（run_total, run_success_total, run_failed_total, run_latency）
   - JSON 结构化日志（Logback JSON encoder + MDC）
   - 分布式追踪（Micrometer Tracing + Zipkin/OTLP）

3. **安全升级**
   - JWT 认证（Spring Security Resource Server）
   - RBAC 权限控制（ROLE_ADMIN, ROLE_APPROVER）

### 短期行动（2 周内）

4. **PostgreSQL 生产验证**
   - 验证连接池配置
   - 验证 Flyway 迁移脚本
   - 创建 application-prod.yml 完整配置

5. **MCP 示例工程**
   - Java MCP Server 示例
   - Python MCP Server 示例
   - Node.js MCP Server 示例

---

*版本：v3.0*
*更新时间：2026-03-18*
*源文件统计：94 个主代码文件 + 32 个测试文件 + 4 个资源文件*
