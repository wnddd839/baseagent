# Base Agent Java 项目介绍

## 1. 项目定位

企业级 **Agentic AI Runtime**，将"执行层"与"决策层"彻底分离，打造零侵入、三步接入的企业级 AI 代理运行时。

## 2. 核心理念

| 理念 | 说明 |
|------|------|
| **零侵入** | 外部系统只需复制一个 Controller 文件，不改任何业务代码，不引入额外依赖 |
| **简单至上** | 接入流程不超过三步，十分钟内跑通 |
| **可治理** | 内置审批机制、审计日志、可中断恢复，满足企业合规需求 |
| **工程复用** | Agent 底座与业务系统完全解耦，可同时调度成百上千个异构系统 |

## 3. 与 Python 版对比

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

## 4. 技术栈

| 技术 | 说明 | 版本 |
|------|------|------|
| Java | 开发语言 | 17+ |
| Spring Boot | 核心框架 | 3.4.1 |
| Spring AI | 大模型集成 | 1.0.0-M6 |
| Spring Data JPA | 数据持久化 | - |
| H2/PostgreSQL | 数据库 | - |
| Spring Security | 安全框架 | - |
| Spring Shell | CLI 支持 | 3.2.4 |
| Micrometer | 监控指标 | - |
| Lombok | 代码简化 | - |
| Jackson | JSON/YAML 处理 | - |

## 5. 核心功能

### 5.1 已完成功能

#### Phase C: System Executor MVP ✅
- **统一执行协议**：SystemExecutor 接口定义
- **HttpExecutor 重构**：适配新接口
- **FileSearchExecutor**：第一个低风险 system
- **集成测试和文档**：外部项目接入规范

#### Phase D: 增强执行器功能 ✅
- **重试机制**：支持指数退避，可配置重试条件
- **熔断器**：支持三种状态（关闭/打开/半开）
- **限流器**：支持令牌桶和滑动窗口算法
- **事件流**：所有执行步骤都有事件记录
- **测试覆盖**：170个测试全部通过

#### 核心能力
- **多步骤执行**：支持步骤依赖、并行执行分组、状态跟踪
- **事件流机制**：完整的事件记录、查询和订阅机制
- **输出审阅**：步骤级别审阅、敏感操作检测、高风险关键词检测
- **恢复机制**：支持暂停、取消、恢复，检查点机制
- **LLM 规划**：LLM 规划和增强简单规划
- **弹性机制**：重试、熔断、限流、超时控制
- **安全机制**：API Key 鉴权、输入校验、错误信息脱敏

### 5.2 开发中功能

#### Phase E: LLM Selector / Planner MVP 🔄
- **智能系统选择**：基于 LLM 的语义理解
- **动态计划生成**：多步骤执行计划生成
- **自适应策略**：基于历史数据动态调整策略

## 6. 项目结构

```
base-agent-java/
├── pom.xml
├── src/main/java/com/baseagent/
│   ├── controller/      # REST API 控制器
│   ├── service/        # 核心业务服务
│   ├── executor/       # 执行器实现
│   ├── model/          # 数据模型
│   ├── repository/     # 数据访问层
│   ├── config/         # 配置类
│   ├── dto/            # 数据传输对象
│   ├── exception/      # 异常处理
│   ├── resilience/     # 弹性机制
│   └── shell/          # CLI 命令
├── src/main/resources/
│   ├── application.yml # 应用配置
│   └── systems/        # 系统清单配置
├── src/test/           # 测试代码
├── docs/               # 项目文档
├── systems/            # 系统清单目录
└── data/               # 工作目录
```

## 7. API 接口

### 7.1 核心接口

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

### 7.2 请求示例

```bash
# 提交任务
curl -X POST http://localhost:9000/run \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -d '{"prompt": "搜索 budget.xlsx 文件"}'

# 查询任务状态
curl http://localhost:9000/run/run_abc123 \
  -H "X-API-Key: your-api-key"

# 审批通过
curl -X POST http://localhost:9000/run/run_abc123/approve \
  -H "X-API-Key: your-api-key"
```

## 8. 快速开始

### 8.1 环境准备

```bash
# 克隆项目
git clone <repository-url>
cd base-agent-java

# 配置环境变量
export OPENAI_API_KEY=your-openai-api-key
export AGENT_API_KEY=your-agent-api-key
```

### 8.2 构建和运行

```bash
# 构建
mvn clean package -DskipTests

# 运行（开发模式）
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar

# 运行（生产模式）
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar --spring.profiles.active=prod
```

### 8.3 验证

```bash
# 健康检查
curl http://localhost:9000/health

# 查看系统列表
curl http://localhost:9000/systems \
  -H "X-API-Key: your-agent-api-key"
```

## 9. 外部系统接入（三步）

### 9.1 复制 Controller

```java
@RestController
@RequestMapping("/agent")
public class AgentController {
    
    @PostMapping("/execute")
    public ResponseEntity<Map<String, Object>> execute(
            @RequestBody Map<String, Object> request) {
        // 你的业务逻辑
        Map<String, Object> result = yourBusinessLogic(request);
        return ResponseEntity.ok(result);
    }
}
```

### 9.2 注册系统

在 `systems/*.yaml` 中配置：

```yaml
id: your-system
name: Your System
description: 系统描述
endpoint: http://localhost:8080/agent/execute
risk_level: low
input_schema:
  type: object
  properties:
    user_input:
      type: string
output_schema:
  type: object
  properties:
    result:
      type: string
```

### 9.3 运行任务

```bash
# 使用 CLI
base-agent-java run "你的任务描述"

# 使用 API
curl -X POST http://localhost:9000/run \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -d '{"prompt": "你的任务描述"}'
```

## 10. 配置说明

### 10.1 核心配置

```yaml
server:
  port: 9000

spring:
  datasource:
    url: jdbc:h2:mem:agentdb  # 开发环境
    # url: jdbc:postgresql://localhost:5432/agentdb  # 生产环境

spring.ai:
  openai:
    api-key: ${OPENAI_API_KEY}
    chat:
      options:
        model: gpt-4o-mini
        temperature: 0.7

agent:
  api-key: ${AGENT_API_KEY}
  http-connect-timeout-ms: 3000
  http-read-timeout-ms: 10000
```

### 10.2 环境变量

| 变量 | 说明 | 默认值 |
|------|------|--------|
| OPENAI_API_KEY | OpenAI API 密钥 | - |
| AGENT_API_KEY | Agent API 密钥 | - |
| SPRING_PROFILES_ACTIVE | 激活的配置文件 | dev |
| SPRING_DATASOURCE_URL | 数据库连接 URL | jdbc:h2:mem:agentdb |

## 11. 监控和运维

### 11.1 健康检查

```bash
curl http://localhost:9000/health
```

### 11.2 指标监控

```bash
# Prometheus 指标
curl http://localhost:9000/actuator/prometheus

# 应用信息
curl http://localhost:9000/actuator/info
```

### 11.3 日志配置

```yaml
logging:
  level:
    com.baseagent: INFO
    org.springframework.ai: WARN
```

## 12. 部署指南

### 12.1 Docker 部署

```bash
# 构建镜像
docker build -t base-agent-java .

# 运行容器
docker run -d \
  -p 9000:9000 \
  -e OPENAI_API_KEY=your-key \
  -e AGENT_API_KEY=your-key \
  base-agent-java
```

### 12.2 Docker Compose

```yaml
version: '3.8'
services:
  agent:
    build: .
    ports:
      - "9000:9000"
    environment:
      - OPENAI_API_KEY=${OPENAI_API_KEY}
      - AGENT_API_KEY=${AGENT_API_KEY}
      - SPRING_PROFILES_ACTIVE=prod
    depends_on:
      - postgres
  
  postgres:
    image: postgres:15
    environment:
      - POSTGRES_DB=agentdb
      - POSTGRES_USER=agent
      - POSTGRES_PASSWORD=agent123
    volumes:
      - postgres_data:/var/lib/postgresql/data

volumes:
  postgres_data:
```

## 13. 开发指南

### 13.1 代码规范

- 使用 Lombok 简化代码
- 遵循 Spring Boot 最佳实践
- 编写单元测试和集成测试
- 使用结构化日志

### 13.2 测试

```bash
# 运行所有测试
mvn test

# 运行特定测试
mvn test -Dtest=ExecutionServiceTest

# 生成测试覆盖率报告
mvn jacoco:report
```

### 13.3 调试

```bash
# 启用调试日志
java -jar target/base-agent-java-1.0.0-SNAPSHOT.jar \
  --logging.level.com.baseagent=DEBUG

# 远程调试
java -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005 \
  -jar target/base-agent-java-1.0.0-SNAPSHOT.jar
```

## 14. 贡献指南

1. Fork 项目
2. 创建功能分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 创建 Pull Request

## 15. 许可证

本项目采用 MIT 许可证 - 查看 [LICENSE](LICENSE) 文件了解详情。

## 16. 联系方式

- 项目维护者：[Your Name]
- 邮箱：[your.email@example.com]
- 项目地址：[GitHub Repository URL]

---

*版本：v1.1 | 更新：2026-03-14*
