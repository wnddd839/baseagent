# 下一步开发计划

## 1. 当前状态总结

### 1.1 已完成功能

| Phase | 功能 | 完成度 |
|-------|------|--------|
| Phase A | 多步骤执行能力 | 100% |
| Phase B | 事件流机制 | 100% |
| Phase C | System Executor MVP | 100% |
| Phase D | 增强执行器（重试/熔断/限流/超时） | 100% |
| Phase E | LLM 选择器与动态计划生成 | 100% |
| Phase F | 测试覆盖率提升 | 100% |
| Phase G | 空指针修复与代码规范 | 100% |
| Phase H | 补充测试（shell/controller 包） | 100% |

### 1.2 测试状态 (2026-03-18)

- **测试数量**：491 个（+63 新增）
- **通过率**：100%
- **覆盖率**：52%（+12%）

### 1.3 覆盖率详情

| 模块 | 覆盖率 | 状态 |
|------|--------|------|
| shell | 93% | ✅ 优秀 |
| mcp | 90% | ✅ 优秀 |
| resilience.circuitbreaker | 98% | ✅ 优秀 |
| resilience.ratelimiter | 97% | ✅ 优秀 |
| resilience.timeout | 85% | ✅ 优秀 |
| resilience.retry | 79% | ✅ 良好 |
| executor | 76% | ✅ 良好 |
| dto | 66% | ✅ 良好 |
| planner | 66% | ✅ 良好 |
| selector.impl | 59% | 🔄 中等 |
| controller | 47% | 🔄 中等 |
| config | 41% | 🔄 中等 |
| service | 37% | ⚠️ 需提升 |
| model | 30% | ⚠️ 需提升 |

---

## 2. 短期计划（明天 - 2026-03-19）

### 2.1 测试覆盖率继续提升

**目标**：将总体覆盖率从 52% 提升至 **65%**

| 模块 | 当前覆盖率 | 目标覆盖率 | 优先级 |
|------|-----------|-----------|--------|
| service | 37% | 55% | P0 |
| model | 30% | 50% | P0 |
| config | 41% | 60% | P1 |
| controller | 47% | 60% | P1 |

**具体任务**：

1. **service 包补充测试** (预计 2 小时)
   - `CapabilitiesService` - 新增测试
   - `EnhancedExecutionService` - 新增测试
   - `EnhancedPlannerService` - 新增测试
   - `EnhancedPolicyService` - 新增测试

2. **model 包补充测试** (预计 1 小时)
   - `ExecutionPlan` 实体测试
   - `ApprovalRequest` 实体测试
   - `Checkpoint` 实体测试
   - `ExecutionEvent` 实体测试

3. **config 包补充测试** (预计 1 小时)
   - `AgentProperties` 配置测试
   - `PlannerConfig` 配置测试
   - `JacksonConfig` 配置测试

### 2.2 代码质量优化

**目标**：消除剩余代码异味

| 任务 | 说明 | 优先级 |
|------|------|--------|
| PlannerService 构造器注入 | 将 @Autowired 改为 @RequiredArgsConstructor | P1 |
| CheckpointService 构造器注入 | 将 @Autowired 改为 @RequiredArgsConstructor | P1 |
| EventService 构造器注入 | 将 @Autowired 改为 @RequiredArgsConstructor | P1 |

### 2.3 文档更新

| 任务 | 说明 | 优先级 |
|------|------|--------|
| 更新 README 测试统计 | 反映最新测试数量和覆盖率 | P1 |
| 更新 API 文档 | 补充新增接口说明 | P2 |

---

## 3. 中期计划（本周 - 2026-03-22）

### 3.1 集成测试

**目标**：添加端到端集成测试

| 任务 | 说明 | 优先级 |
|------|------|--------|
| REST API 集成测试 | 使用 @SpringBootTest 测试完整流程 | P0 |
| CLI 集成测试 | 测试 Spring Shell 命令 | P1 |
| 数据库集成测试 | 使用 Testcontainers 测试 JPA 层 | P1 |

### 3.2 可观测性增强

| 任务 | 说明 | 优先级 |
|------|------|--------|
| Prometheus 指标埋点 | 任务成功率、延迟、LLM 错误率 | P0 |
| 结构化 JSON 日志 | Logback JSON + MDC | P0 |
| 分布式追踪 | Micrometer Tracing + Zipkin | P1 |

### 3.3 安全加固

| 任务 | 说明 | 优先级 |
|------|------|--------|
| JWT 认证 | 升级 API Key → JWT | P0 |
| RBAC 权限 | ROLE_ADMIN, ROLE_APPROVER | P1 |
| 请求限流 | 基于 IP/用户的限流 | P1 |

---

## 4. 长期计划（1-2周）

### 4.1 生产就绪

| 任务 | 说明 | 优先级 |
|------|------|--------|
| PostgreSQL 生产验证 | 连接池、迁移脚本 | P0 |
| Docker 多阶段构建 | 减小镜像体积 | P1 |
| 健康检查增强 | DB、LLM 连接检查 | P1 |

### 4.2 高级特性

| 任务 | 说明 | 优先级 |
|------|------|--------|
| DAG 执行 | dependsOn + 并行执行 | P2 |
| 条件分支 | if/else 条件逻辑 | P2 |
| Webhook 回调 | 执行完成通知 | P2 |

---

## 5. 验证标准

每次迭代交付需满足：

- [ ] 所有测试通过 (`mvn test`)
- [ ] 覆盖率达标 (`mvn verify`)
- [ ] 无新增 LSP 错误
- [ ] 文档已更新

---

## 6. 今日工作总结 (2026-03-18)

### 已完成

| 类别 | 内容 |
|------|------|
| 空指针修复 | 4 处 NPE 风险修复 |
| 代码规范 | 字段注入 → 构造器注入 |
| 异常处理 | RuntimeException → 自定义异常 |
| 新增测试 | 63 个测试用例 |
| 覆盖率提升 | 40% → 52% (+12%) |
| shell 包 | 0% → 93% |

### 测试统计

```
Tests run: 491, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

---

*版本：v2.0 | 更新：2026-03-18*
