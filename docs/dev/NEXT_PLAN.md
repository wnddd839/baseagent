# 下一步开发计划（2026 生产化版本）

## 1. 目标与定位

本计划是 `PRODUCTION_EVOLUTION_2026.md` 的执行分解版，聚焦 4 周内完成 P0 剩余项，并启动 P1。

- 主目标：将 Base Agent Java 从"核心功能就绪"升级到"可生产发布"
- 时间范围：第 1 周 ~ 第 4 周
- 验收口径：每周有明确交付物、测试结果、回滚策略

---

## 2. 当前基线（2026-03-18）

### 已完成（基线）

| 模块 | 状态 | 说明 |
|------|------|------|
| 动态系统注册 | ✅ 完成 | `/systems` CRUD API + DB 持久化 + YAML 冷启动 |
| MCP 协议客户端 | ✅ 完成 | `HttpJsonRpcMcpClient`（tools/list, tools/call） |
| 能力自描述 | ✅ 完成 | `GET /capabilities` 支持 systemId 过滤 |
| LLM 规划器 | ✅ 完成 | `PlannerService` + Fallback + 依赖分析 + 计划优化 |
| LLM 系统选择器 | ✅ 完成 | `CompositeSystemSelector`（规则→LLM→缓存） |
| 弹性能力 | ✅ 完成 | 重试 + 断路器 + 限流 + 超时 |
| 审批流程 | ✅ 完成 | approve/reject/resume 完整链路 |
| 异常处理 | ✅ 完成 | 自定义异常体系 + GlobalExceptionHandler |
| 数据库迁移 | ✅ 完成 | Flyway V1 系统清单表 |
| 核心测试 | ✅ 完成 | 428 个测试用例 |

### 主要缺口

| 缺口 | 当前状态 | 目标状态 | 差距 |
|------|----------|----------|------|
| 测试覆盖率 | ~40% | 80% | -40% |
| Prometheus 埋点 | 依赖已引入 | 可观测 | 待埋点 |
| JSON 结构化日志 | 默认日志 | Logback JSON + MDC | 待配置 |
| JWT 认证 | API Key | JWT/OAuth2 + RBAC | 待升级 |
| PostgreSQL 生产验证 | 配置文件就绪 | 生产可部署 | 待验证 |
| MCP 示例工程 | 无 | Java/Python/Node 示例 | 待创建 |

---

## 3. 4 周实施计划

## Week 1：测试覆盖率提升（40% → 60%）

### 交付内容
1. 核心服务单元测试补充
2. 集成测试补充
3. JaCoCo 覆盖率报告

### 开发项目拆解

1. **ExecutionService 测试补充**
   - 补充 approve/reject/resume 边界条件测试
   - 补充 MCP 执行路径测试
   - 补充异常场景测试（RunNotFoundException, SystemNotFoundException）

2. **SystemRegistryService 测试补充**
   - 补充动态注册/更新/删除测试
   - 补充并发更新测试
   - 补充 YAML 冷启动导入测试

3. **CapabilitiesService 测试补充**
   - 补充 MCP 工具列表解析测试
   - 补充 systemId 过滤测试
   - 补充执行模式路由测试

4. **Selector 模块测试补充**
   - 补充 LLM 选择器回退测试
   - 补充缓存过期测试
   - 补充复合选择器编排测试

### 验收标准
- 核心服务（ExecutionService, SystemRegistryService, CapabilitiesService）单测覆盖率达 80%+
- 整体覆盖率从 40% 提升到 60%+
- 所有新增测试通过

### 风险与应对
- 风险：部分代码难以测试（如 LLM 调用）
- 应对：使用 Mockito mock 外部依赖，聚焦业务逻辑测试

---

## Week 2：可观测性三件套

### 交付内容
1. Prometheus 指标埋点
2. JSON 结构化日志 + MDC
3. 分布式追踪（Micrometer Tracing）

### 开发项目拆解

1. **指标埋点**
   - 新增计数器：run_total, run_success_total, run_failed_total
   - 新增计时器：run_latency, llm_latency, approval_wait_latency
   - 新增标签：systemId, status, errorType, executionMode
   - 验证 `/actuator/prometheus` 端点

2. **日志治理**
   - 配置 Logback JSON encoder
   - 请求入口注入 MDC：runId, stepId, userId, traceId
   - 统一错误日志字段：errorCode, errorMessage, stackHash
   - 验证日志输出格式

3. **链路追踪**
   - 启用 Micrometer Tracing
   - 配置 OTLP/Zipkin 导出
   - 打通 API → Service → Executor 链路
   - 验证 trace 采样率配置

### 验收标准
- `/actuator/prometheus` 指标可用
- 日志包含 runId、stepId、traceId
- 关键链路均可追踪（API → Planner → Executor）

### 风险与应对
- 风险：指标过多影响性能
- 应对：仅埋点关键指标，使用采样控制

---

## Week 3：安全升级（JWT + RBAC）

### 交付内容
1. JWT 认证（Spring Security Resource Server）
2. RBAC 权限控制（ROLE_ADMIN, ROLE_APPROVER）
3. HTTPS 配置

### 开发项目拆解

1. **JWT 认证**
   - 引入 spring-boot-starter-oauth2-resource-server
   - 配置 JWT issuer 和 audience
   - 替换 API Key 鉴权为 JWT 校验
   - 保留 API Key 作为内部调试模式

2. **RBAC 权限控制**
   - 定义角色：ROLE_ADMIN, ROLE_APPROVER, ROLE_USER
   - 审批接口加 `@PreAuthorize("hasRole('APPROVER')")`
   - 系统管理接口加 `@PreAuthorize("hasRole('ADMIN')")`
   - 任务提交接口保持基础认证

3. **安全加固**
   - 配置 HTTPS（可选，生产环境必须）
   - 添加安全 Headers（HSTS, X-Content-Type-Options 等）
   - 敏感字段脱敏（日志中不输出 API Key、JWT Token）

### 验收标准
- 未认证访问受限接口被 401 拒绝
- 角色不足访问审批接口被 403 拒绝
- 审批接口仅 ROLE_APPROVER 可访问
- 安全扫描无高危配置项

### 风险与应对
- 风险：安全改造影响联调效率
- 应对：保留 `spring.security.debug=true` 开关，内网调试时可临时启用

---

## Week 4：PostgreSQL 生产验证 + MCP 示例

### 交付内容
1. PostgreSQL 生产配置验证
2. Flyway 迁移脚本完善
3. MCP 示例工程（Java/Python/Node）

### 开发项目拆解

1. **PostgreSQL 验证**
   - 配置 HikariCP 连接池参数
   - 验证 Flyway 迁移脚本在 PostgreSQL 上执行
   - 验证 JSON/JSONB 字段序列化
   - 创建 `application-prod.yml` 完整配置

2. **MCP 示例工程**
   - Java MCP Server 示例（Spring Boot）
   - Python MCP Server 示例（FastAPI）
   - Node.js MCP Server 示例（Express）
   - 联调验证清单

3. **文档更新**
   - 更新部署指南
   - 更新 MCP 接入指南
   - 更新故障排查手册

### 验收标准
- PostgreSQL 环境下全量测试通过
- 至少 2 个 MCP 示例通过联调
- 文档与代码一致

### 风险与应对
- 风险：PostgreSQL 兼容性问题
- 应对：使用 Testcontainers 进行集成测试

---

## 4. 本周立即行动项（建议）

### Day 1-2：测试覆盖率提升
- 补充 ExecutionService 单测（approve/reject/resume 边界条件）
- 补充 SystemRegistryService 单测（CRUD + 并发）
- 运行 `mvn test` 验证

### Day 3-4：Prometheus 埋点
- 在 ExecutionService 中添加计数器和计时器
- 在 PlannerService 中添加 LLM 调用指标
- 验证 `/actuator/prometheus` 端点

### Day 5：JSON 结构化日志
- 配置 Logback JSON encoder
- 在请求入口注入 MDC
- 验证日志输出格式

---

## 5. 完成定义（DoD）

每个任务完成必须满足：

1. 有代码变更与配置变更
2. 有自动化测试并通过
3. 有文档与示例更新
4. 有监控与日志可观测性验证
5. 有回滚方案或 feature flag

---

## 6. 与其他文档关系

- 总体路线：`PRODUCTION_EVOLUTION_2026.md`
- 任务清单：`IMPLEMENTATION_BACKLOG_2026.md`
- 历史修复：`TECHNICAL_DEBT.md`
- 对外说明：`README.md`

---

*版本：v3.0*
*最后更新：2026-03-18*
*源文件统计：94 个主代码文件 + 32 个测试文件*
