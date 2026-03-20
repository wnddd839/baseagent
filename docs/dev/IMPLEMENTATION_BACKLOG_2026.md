# 2026 生产演进开发 Backlog（可执行版）

## 使用说明

- 状态：TODO / DOING / DONE
- 优先级：P0 / P1 / P2
- 每个任务完成必须满足：代码 + 测试 + 文档

---

## P0：必须完成

### ✅ P0-REG-01 系统清单持久化模型
- 状态：DONE
- 输出物：`SystemManifestEntity`、Repository、Mapper
- 验收：支持 CRUD，字段校验完整
- 完成日期：2026-03-17

### ✅ P0-REG-02 Flyway 初始化迁移
- 状态：DONE
- 输出物：`V1__init_system_manifest.sql`
- 验收：本地可重复迁移，回滚策略明确
- 完成日期：2026-03-17

### ✅ P0-REG-03 动态注册 API
- 状态：DONE
- 输出物：`POST /systems`、`PUT /systems/{id}`、`DELETE /systems/{id}`
- 验收：鉴权生效，参数非法返回统一错误
- 完成日期：2026-03-17

### ✅ P0-REG-04 注册缓存一致性
- 状态：DONE
- 输出物：SystemRegistryService 双写与缓存刷新逻辑
- 验收：更新后无需重启即可生效
- 完成日期：2026-03-17

### ✅ P0-REG-05 YAML 导入兼容
- 状态：DONE
- 输出物：YAML 初始化导入器（仅冷启动）
- 验收：DB 优先，YAML 不覆盖在线变更
- 完成日期：2026-03-17

### ✅ P0-MCP-01 MCP 客户端接入
- 状态：DONE
- 输出物：`McpClient` 接口 + `HttpJsonRpcMcpClient` 实现
- 验收：能成功调用 `tools/list`
- 完成日期：2026-03-17

### ✅ P0-MCP-02 执行引擎 MCP 化
- 状态：DONE
- 输出物：MCP Executor + 运行模式开关
- 验收：`tools/call` 跑通，失败可回退 HTTP
- 完成日期：2026-03-17

### ✅ P0-MCP-03 能力自描述接口
- 状态：DONE
- 输出物：`GET /capabilities` + 过滤参数
- 验收：返回系统、操作、输入输出 Schema
- 完成日期：2026-03-17

### 🔄 P0-MCP-04 MCP 示例工程
- 状态：TODO
- 输出物：Java / Python / Node 最小示例
- 验收：至少 2 个示例通过联调
- 计划：Week 4

### 🔄 P0-TEST-01 测试覆盖率提升
- 状态：DOING
- 输出物：核心服务单测覆盖率达 80%+
- 验收：JaCoCo 报告显示覆盖率 ≥ 80%
- 当前进度：~40%
- 计划：Week 1

### 🔄 P0-DB-01 PostgreSQL 生产配置
- 状态：TODO
- 输出物：`application-prod.yml` 数据源与连接池参数
- 验收：生产 profile 可启动并连接数据库
- 计划：Week 4

### 🔄 P0-DB-02 关键表结构收敛
- 状态：TODO
- 输出物：run_record / execution_plan / approval_request / system_manifest 迁移脚本
- 验收：表结构可覆盖现有核心用例
- 计划：Week 4

---

## P1：推荐完成

### 🔄 P1-OBS-01 指标体系
- 状态：TODO
- 输出物：任务/审批/LLM 指标埋点
- 验收：`/actuator/prometheus` 可观测
- 计划：Week 2

### 🔄 P1-OBS-02 JSON 结构化日志
- 状态：TODO
- 输出物：Logback JSON 配置 + MDC 注入
- 验收：日志包含 runId、stepId、traceId
- 计划：Week 2

### 🔄 P1-OBS-03 分布式追踪
- 状态：TODO
- 输出物：Micrometer Tracing + Zipkin/OTLP
- 验收：端到端链路可查询
- 计划：Week 2

### 🔄 P1-SEC-01 JWT 认证
- 状态：TODO
- 输出物：Resource Server 配置与 JWT 校验
- 验收：匿名访问受限接口被拒绝
- 计划：Week 3

### 🔄 P1-SEC-02 RBAC 权限控制
- 状态：TODO
- 输出物：`ROLE_APPROVER`、`ROLE_ADMIN` 权限策略
- 验收：审批类接口权限校验通过
- 计划：Week 3

### 🔄 P1-SEC-03 HTTPS 与安全头
- 状态：TODO
- 输出物：TLS 配置、HSTS 与安全 Header
- 验收：安全扫描无高危配置项
- 计划：Week 3

### ✅ P1-RES-01 重试与断路器
- 状态：DONE
- 输出物：Retry + CircuitBreaker 配置
- 验收：下游故障可自动熔断与恢复
- 完成日期：2026-03-14

### ✅ P1-RES-02 限流器与超时管理
- 状态：DONE
- 输出物：TokenBucketRateLimiter + DefaultTimeoutManager
- 验收：限流和超时策略生效
- 完成日期：2026-03-14

### 🔄 P1-RES-03 步骤级错误策略
- 状态：TODO
- 输出物：`FAIL/SKIP/RETRY` 策略执行逻辑
- 验收：不同策略行为符合预期
- 计划：Week 4+

---

## P2：可选

### ❌ P2-DAG-01 PlanStep 依赖字段
- 状态：TODO
- 输出物：`dependsOn`、`outputMapping`
- 验收：模型与序列化兼容

### ❌ P2-DAG-02 DAG 拓扑执行器
- 状态：TODO
- 输出物：拓扑排序 + 并行执行 PoC
- 验收：复杂计划可正确执行

### ❌ P2-RAG-01 pgvector 接入
- 状态：TODO
- 输出物：向量表、索引、写入流程
- 验收：向量检索可返回相关文档

### ❌ P2-RAG-02 Planner 检索增强
- 状态：TODO
- 输出物：检索结果注入 Prompt
- 验收：规划质量在样例集上可提升

---

## 质量门禁（适用于全部任务）

1. 单元测试必须通过
2. 关键链路至少一条集成测试
3. README 或开发文档必须更新
4. 有降级与回滚说明

---

## 进度统计

| 优先级 | 总数 | 已完成 | 进行中 | 待开始 |
|--------|------|--------|--------|--------|
| P0 | 12 | 8 | 1 | 3 |
| P1 | 9 | 2 | 0 | 7 |
| P2 | 4 | 0 | 0 | 4 |
| **合计** | **25** | **10** | **1** | **14** |

---

*版本：v2.0*
*更新时间：2026-03-18*
*源文件统计：94 个主代码文件 + 32 个测试文件*
