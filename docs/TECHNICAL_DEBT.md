# 技术债务文档

## 1. 概述

本文档记录 Base Agent Java 项目中的技术债务，包括已识别的问题、修复状态和待处理事项。

---

## 2. 已修复问题

### 2.1 Phase D 修复记录

| 编号 | 问题描述 | 修复方案 | 状态 |
|------|----------|----------|------|
| TD-001 | 审批关联一致性校验缺失 | 在 approve() 方法中添加 runId 校验 | ✅ 已修复 |
| TD-002 | approve 后 currentStep 状态未恢复 | 审批通过后恢复 currentStep 到原始步骤ID | ✅ 已修复 |
| TD-003 | 错误信息泄露内部状态/ID | 创建 BaseAgentException + GlobalExceptionHandler | ✅ 已修复 |
| TD-004 | JDTLS 无法识别 Lombok 注解 | 配置 .idea/compiler.xml Lombok 处理器 | ✅ 已修复 |
| TD-005 | RunResponse.fromRunRecord() 缺少 null 检查 | 添加 null 检查和错误响应 | ✅ 已修复 |
| TD-006 | findByKeyword() keywords 可能为 null | 添加 null 和空列表检查 | ✅ 已修复 |
| TD-007 | selectSystem() 无系统注册时返回 null | 添加空检查和警告日志 | ✅ 已修复 |

### 2.2 Phase G: 空指针修复与代码规范 (2026-03-18)

| 编号 | 问题描述 | 修复方案 | 状态 |
|------|----------|----------|------|
| TD-017 | ExecutionService 空指针风险 | 添加 executorRegistry/mcpClient null 检查 | ✅ 已修复 |
| TD-018 | selectSystem() 返回 null | 改为返回 Optional<SystemManifest> | ✅ 已修复 |
| TD-019 | PlannerService 类型转换不安全 | 添加 safeGetString/safeGetMap 辅助方法 | ✅ 已修复 |
| TD-020 | ResilientSystemExecutor NPE 风险 | 明确的 null 检查 | ✅ 已修复 |
| TD-021 | ExecutionService 字段注入 | 改为构造器注入 @RequiredArgsConstructor | ✅ 已修复 |
| TD-022 | PlannerService 抛出 RuntimeException | 改为 ExecutionException 自定义异常 | ✅ 已修复 |

### 2.3 Phase H: 测试覆盖率提升 (2026-03-18)

| 编号 | 问题描述 | 修复方案 | 状态 |
|------|----------|----------|------|
| TD-023 | PolicyService 无测试 | 新增 PolicyServiceTest - 13 个测试 | ✅ 已修复 |
| TD-024 | AgentController 无测试 | 新增 AgentControllerTest - 10 个测试 | ✅ 已修复 |
| TD-025 | GlobalExceptionHandler 测试不完整 | 补充 5 个测试用例 | ✅ 已修复 |
| TD-026 | shell 包零覆盖 | 新增 AgentShellCommandsTest - 13 个测试 | ✅ 已修复 |
| TD-027 | SystemRegistrationController 无测试 | 新增测试 - 3 个测试 | ✅ 已修复 |
| TD-028 | CapabilitiesController 无测试 | 新增测试 - 2 个测试 | ✅ 已修复 |

**测试结果**：
```
Tests run: 491, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

**覆盖率变化**：

| 模块 | 提升前 | 提升后 | 变化 |
|------|--------|--------|------|
| shell | 0% | 93% | +93% ✅ |
| controller | 24% | 47% | +23% ✅ |
| dto | 41% | 66% | +25% ✅ |
| 总体 | 40% | 52% | +12% |

### 2.3 核心修复详情

#### TD-003: 错误信息泄露内部状态

**问题**：错误响应包含内部状态信息、数据库ID等敏感信息

**修复方案**：
1. 创建自定义异常类，分离内部消息和用户友好消息
2. 创建全局异常处理器 (GlobalExceptionHandler)
3. 更新 Service/Controller 层使用自定义异常

**新增文件**：
- `exception/BaseAgentException.java` - 基础异常类
- `exception/RunNotFoundException.java`
- `exception/ApprovalException.java`
- `exception/ExecutionException.java`
- `exception/SystemNotFoundException.java`
- `exception/InvalidStateException.java`
- `exception/PlanNotFoundException.java`
- `config/GlobalExceptionHandler.java`

---

## 3. 待处理技术债

### 3.1 高优先级 (P0)

#### TD-008: 测试覆盖率不足 (已部分修复)

**问题描述**：
- 总体覆盖率仅 40%
- 部分核心模块覆盖率较低

**修复进展 (2026-03-18)**：

| 模块 | 修复前 | 修复后 | 状态 |
|------|--------|--------|------|
| shell | 0% | 93% | ✅ 已修复 |
| controller | 24% | 47% | ✅ 已修复 |
| dto | 41% | 66% | ✅ 已修复 |
| service | 37% | 37% | 🔄 待继续 |
| model | 30% | 30% | 🔄 待继续 |

**总体覆盖率**：40% → **52%** (+12%)

**新增测试**：
- `PolicyServiceTest.java` - 13 个测试
- `AgentControllerTest.java` - 10 个测试
- `GlobalExceptionHandlerTest.java` - 5 个测试
- `SystemRegistrationControllerTest.java` - 3 个测试
- `CapabilitiesControllerTest.java` - 2 个测试
- `AgentShellCommandsTest.java` - 13 个测试

**剩余工作**：
1. service 包补充到 60%
2. model 包补充到 50%
3. 集成测试添加

**预计工作量**：1-2天

---

### 3.2 中优先级 (P1)

#### TD-010: 缺少数据库索引

**问题描述**：高频查询字段未建立索引

**影响范围**：
- RunRecord.runId 查询
- RunRecord.status 查询
- ApprovalRequest.runId 查询

**修复方案**：
```java
// 在实体类中添加索引定义
@Table(indexes = {
    @Index(name = "idx_run_record_run_id", columnList = "runId"),
    @Index(name = "idx_run_record_status", columnList = "status"),
    @Index(name = "idx_approval_request_run_id", columnList = "runId")
})
```

**预计工作量**：0.5天

---

#### TD-011: 硬编码配置值

**问题描述**：部分配置值硬编码在代码中

**影响范围**：
- 默认超时值
- 重试次数
- 缓存 TTL

**修复方案**：迁移到 application.yml 配置

**预计工作量**：1天

---

#### TD-012: 缺少集成测试

**问题描述**：仅有单元测试，缺少端到端集成测试

**影响范围**：无法验证完整业务流程

**修复方案**：
1. 添加 Spring Boot Test 集成测试
2. 添加 @SpringBootTest 注解的测试类

**预计工作量**：2-3天

---

### 3.3 低优先级 (P2)

#### TD-013: 代码重复

**问题描述**：存在重复的业务逻辑代码

**影响范围**：
- ExecutionService 和 EnhancedExecutionService 部分逻辑重复
- PolicyService 和 EnhancedPolicyService 部分逻辑重复

**修复方案**：
1. 提取公共逻辑到工具类
2. 使用模板方法模式重构

**预计工作量**：2天

---

#### TD-014: 异常处理不一致

**问题描述**：不同模块的异常处理方式不一致

**影响范围**：代码维护困难，错误处理风险

**修复方案**：
1. 统一异常类型
2. 统一错误响应格式

**预计工作量**：1天

---

#### TD-015: 缺少日志脱敏

**问题描述**：日志中可能输出敏感信息

**影响范围**：安全合规风险

**修复方案**：
1. 添加日志脱敏过滤器
2. 敏感字段配置化

**预计工作量**：1天

---

#### TD-016: 配置管理混乱

**问题描述**：配置分散在多处，缺乏统一管理

**影响范围**：维护困难，容易出错

**修复方案**：
1. 统一配置到 AgentProperties
2. 添加配置验证

**预计工作量**：1-2天

---

## 4. 架构优化建议

### 4.1 模块化重构

**建议**：将核心服务拆分为独立模块

```
com.baseagent/
├── core/                    # 核心域
│   ├── model/              # 领域模型
│   ├── repository/         # 数据访问
│   └── exception/         # 异常定义
├── execution/              # 执行域
│   ├── service/           # 执行服务
│   ├── executor/          # 执行器
│   └── resilience/        # 弹性机制
├── planning/               # 规划域
│   ├── service/           # 规划服务
│   ├── selector/          # 选择器
│   └── generator/         # 计划生成器
└── api/                   # 接口层
    ├── controller/        # REST 控制器
    ├── shell/             # CLI 命令
    └── dto/               # 数据传输对象
```

### 4.2 设计模式应用

| 场景 | 推荐模式 | 收益 |
|------|----------|------|
| 执行器扩展 | 装饰器模式 | 弹性功能可插拔 |
| 选择器组合 | 组合模式 | 灵活编排选择逻辑 |
| 计划生成 | 策略模式 | 易于切换生成算法 |
| 异常处理 | 策略模式 | 统一错误处理 |

---

## 5. 安全相关

### 5.1 已修复安全问题

| 编号 | 问题 | 状态 |
|------|------|------|
| SEC-001 | API Key 鉴权缺失 | ✅ 已修复 |
| SEC-002 | 输入校验不足 | ✅ 已修复 |
| SEC-003 | 错误信息泄露 | ✅ 已修复 |

### 5.2 待处理安全问题

| 编号 | 问题 | 优先级 | 状态 |
|------|------|--------|------|
| SEC-004 | 日志敏感信息泄露 | P2 | 待处理 |
| SEC-005 | 缺少请求限流 | P1 | 待处理 |

---

## 6. 性能相关

### 6.1 已优化项

| 优化项 | 状态 |
|--------|------|
| HTTP 超时配置 | ✅ 已完成 |
| 连接池配置 | ✅ 已完成 |

### 6.2 待优化项

| 优化项 | 优先级 | 状态 |
|--------|--------|------|
| 数据库查询优化 | P0 | 待处理 |
| 缓存策略 | P1 | 待处理 |
| 异步处理 | P2 | 待处理 |

---

## 7. 偿还计划

### 7.1 短期（1-2周）

| 任务 | 预计时间 |
|------|----------|
| TD-008: 测试覆盖率提升 | 2-3天 |
| TD-009: N+1 查询优化 | 1-2天 |
| TD-010: 数据库索引 | 0.5天 |

### 7.2 中期（1-2月）

| 任务 | 预计时间 |
|------|----------|
| TD-012: 集成测试 | 2-3天 |
| TD-013: 代码重构 | 2天 |
| TD-015: 日志脱敏 | 1天 |

### 7.3 长期（3-6月）

| 任务 | 预计时间 |
|------|----------|
| TD-014: 异常处理统一 | 1天 |
| TD-016: 配置管理重构 | 1-2天 |
| 模块化重构 | 5-7天 |

---

## 8. 监控与预防

### 8.1 预防措施

1. **代码规范**：强制执行代码审查
2. **测试要求**：新增代码覆盖率不低于模块当前水平
3. **技术债务预算**：每个迭代预留 20% 时间处理技术债

### 8.2 监控指标

| 指标 | 目标值 |
|------|--------|
| 测试覆盖率 | ≥ 60% |
| 代码重复率 | ≤ 5% |
| 安全漏洞数 | 0 |
| 技术债务增长率 | ≤ 10%/月 |

---

## 9. 回滚方案

### 9.1 通用回滚步骤

1. 确认问题影响范围
2. 创建问题快照
3. 回滚相关文件
4. 执行回归测试
5. 验证功能正常

### 9.2 关键文件备份

建议在修改前备份以下关键文件：
- `ExecutionService.java`
- `SystemRegistryService.java`
- `PolicyService.java`
- `pom.xml`

---

*版本：v1.0 | 更新：2026-03-16*
