# Base Agent Java 部署与开发指南

## 文档概述

本文档详细说明如何将 Base Agent Java 部署到生产环境，包括 Docker 容器化、PostgreSQL 数据库配置、监控设置等。适用于 10-20 人规模的企业内部使用，并为未来开源做准备。

---

## 1. 系统架构概览

### 1.1 生产环境架构

```
┌─────────────────────────────────────────────────────────────┐
│                    生产环境架构                              │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│  ┌─────────────┐    ┌─────────────┐    ┌─────────────┐     │
│  │   Nginx     │    │   Agent     │    │ PostgreSQL  │     │
│  │  (反向代理)  │───▶│   Runtime   │───▶│  (数据库)   │     │
│  │  :80/:443   │    │   :9000     │    │  :5432      │     │
│  └─────────────┘    └─────────────┘    └─────────────┘     │
│         │                   │                   │          │
│         │                   │                   │          │
│         ▼                   ▼                   ▼          │
│  ┌─────────────┐    ┌─────────────┐    ┌─────────────┐     │
│  │   SSL/TLS   │    │   监控      │    │   备份      │     │
│  │   证书      │    │ Prometheus  │    │   策略      │     │
│  └─────────────┘    └─────────────┘    └─────────────┘     │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 1.2 组件说明

| 组件 | 用途 | 端口 | 必要性 |
|------|------|------|--------|
| **Base Agent** | 核心运行时 | 9000 | 必须 |
| **PostgreSQL** | 数据持久化 | 5432 | 必须 |
| **Nginx** | 反向代理、SSL终止 | 80/443 | 推荐 |
| **Prometheus** | 监控指标收集 | 9090 | 可选 |
| **Grafana** | 监控可视化 | 3000 | 可选 |

---

## 2. 环境准备

### 2.1 服务器要求

#### 最低配置（10人使用）
- **CPU**: 2核
- **内存**: 4GB
- **存储**: 50GB SSD
- **操作系统**: Ubuntu 22.04 LTS / CentOS 8+

#### 推荐配置（20人使用）
- **CPU**: 4核
- **内存**: 8GB
- **存储**: 100GB SSD
- **操作系统**: Ubuntu 22.04 LTS

### 2.2 软件依赖

```bash
# 更新系统
sudo apt update && sudo apt upgrade -y

# 安装基础工具
sudo apt install -y curl wget git vim htop

# 安装 Docker
curl -fsSL https://get.docker.com -o get-docker.sh
sudo sh get-docker.sh
sudo usermod -aG docker $USER

# 安装 Docker Compose
sudo curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
sudo chmod +x /usr/local/bin/docker-compose

# 验证安装
docker --version
docker-compose --version
```

### 2.3 目录结构规划

```
/opt/base-agent/
├── docker-compose.yml          # Docker编排文件
├── .env                        # 环境变量
├── config/
│   ├── application.yml         # 应用配置
│   ├── nginx.conf              # Nginx配置
│   └── prometheus.yml          # Prometheus配置
├── data/
│   ├── postgres/               # PostgreSQL数据
│   ├── agent/                  # Agent工作目录
│   └── logs/                   # 日志目录
├── systems/                    # 系统清单目录
│   └── systems_guide.yaml
├── backup/                     # 备份目录
└── scripts/                    # 脚本目录
    ├── backup.sh
    ├── restore.sh
    └── health-check.sh
```

---

## 3. Docker 容器化部署

### 3.1 创建 Dockerfile

```dockerfile
# 文件: Dockerfile
# 多阶段构建，优化镜像大小

# 阶段1: 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 复制 pom.xml 并下载依赖（利用缓存）
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 复制源代码并构建
COPY src ./src
RUN mvn clean package -DskipTests -B

# 阶段2: 运行阶段
FROM eclipse-temurin:17-jre-alpine

# 安装必要工具
RUN apk add --no-cache curl tzdata

# 设置时区
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 创建应用用户
RUN addgroup -g 1001 -S agent && \
    adduser -u 1001 -S agent -G agent

# 创建应用目录
WORKDIR /app
RUN mkdir -p /app/data /app/logs /app/systems && \
    chown -R agent:agent /app

# 从构建阶段复制jar文件
COPY --from=build /app/target/*.jar app.jar

# 复制配置文件
COPY --from=build /app/src/main/resources/application.yml ./config/

# 切换到应用用户
USER agent

# 暴露端口
EXPOSE 9000

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -f http://localhost:9000/actuator/health || exit 1

# 启动命令
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-Dspring.config.additional-location=file:/app/config/", \
    "-jar", "app.jar"]
```

### 3.2 创建 docker-compose.yml

```yaml
# 文件: docker-compose.yml
version: '3.8'

services:
  # PostgreSQL 数据库
  postgres:
    image: postgres:16-alpine
    container_name: base-agent-postgres
    restart: unless-stopped
    environment:
      POSTGRES_DB: ${POSTGRES_DB:-baseagent}
      POSTGRES_USER: ${POSTGRES_USER:-baseagent}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
    volumes:
      - ./data/postgres:/var/lib/postgresql/data
      - ./scripts/init-db.sql:/docker-entrypoint-initdb.d/init.sql
    ports:
      - "127.0.0.1:5432:5432"  # 仅本地访问
    networks:
      - base-agent-network
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_USER:-baseagent}"]
      interval: 10s
      timeout: 5s
      retries: 5

  # Base Agent 应用
  base-agent:
    build:
      context: .
      dockerfile: Dockerfile
    container_name: base-agent-app
    restart: unless-stopped
    depends_on:
      postgres:
        condition: service_healthy
    environment:
      # 数据库配置
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/${POSTGRES_DB:-baseagent}
      SPRING_DATASOURCE_USERNAME: ${POSTGRES_USER:-baseagent}
      SPRING_DATASOURCE_PASSWORD: ${POSTGRES_PASSWORD}
      
      # 应用配置
      SERVER_PORT: 9000
      AGENT_API_KEY: ${AGENT_API_KEY}
      OPENAI_API_KEY: ${OPENAI_API_KEY:-}
      OPENAI_BASE_URL: ${OPENAI_BASE_URL:-https://api.openai.com}
      OPENAI_MODEL: ${OPENAI_MODEL:-gpt-4o-mini}
      
      # 日志配置
      LOGGING_LEVEL_COM_BASEAGENT: INFO
      LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_AI: WARN
    volumes:
      - ./data/agent:/app/data
      - ./data/logs:/app/logs
      - ./systems:/app/systems:ro
      - ./config/application.yml:/app/config/application.yml:ro
    ports:
      - "9000:9000"
    networks:
      - base-agent-network
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:9000/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3
      start_period: 60s

  # Nginx 反向代理（可选）
  nginx:
    image: nginx:alpine
    container_name: base-agent-nginx
    restart: unless-stopped
    depends_on:
      - base-agent
    volumes:
      - ./config/nginx.conf:/etc/nginx/nginx.conf:ro
      - ./data/logs/nginx:/var/log/nginx
      - /etc/letsencrypt:/etc/letsencrypt:ro  # SSL证书
    ports:
      - "80:80"
      - "443:443"
    networks:
      - base-agent-network

  # Prometheus 监控（可选）
  prometheus:
    image: prom/prometheus:latest
    container_name: base-agent-prometheus
    restart: unless-stopped
    volumes:
      - ./config/prometheus.yml:/etc/prometheus/prometheus.yml:ro
      - ./data/prometheus:/prometheus
    ports:
      - "127.0.0.1:9090:9090"  # 仅本地访问
    networks:
      - base-agent-network

  # Grafana 可视化（可选）
  grafana:
    image: grafana/grafana:latest
    container_name: base-agent-grafana
    restart: unless-stopped
    depends_on:
      - prometheus
    environment:
      GF_SECURITY_ADMIN_PASSWORD: ${GRAFANA_PASSWORD:-admin}
    volumes:
      - ./data/grafana:/var/lib/grafana
    ports:
      - "127.0.0.1:3000:3000"  # 仅本地访问
    networks:
      - base-agent-network

networks:
  base-agent-network:
    driver: bridge

volumes:
  postgres-data:
  agent-data:
  prometheus-data:
  grafana-data:
```

### 3.3 创建环境变量文件

```bash
# 文件: .env
# 复制此文件并填入实际值

# PostgreSQL 配置
POSTGRES_DB=baseagent
POSTGRES_USER=baseagent
POSTGRES_PASSWORD=your_strong_password_here

# 应用配置
AGENT_API_KEY=your_agent_api_key_here
OPENAI_API_KEY=sk-your-openai-key-here
OPENAI_BASE_URL=https://api.openai.com
OPENAI_MODEL=gpt-4o-mini

# Grafana 配置
GRAFANA_PASSWORD=your_grafana_password

# 时区
TZ=Asia/Shanghai
```

### 3.4 创建应用配置文件

```yaml
# 文件: config/application.yml
server:
  port: 9000
  shutdown: graceful

spring:
  application:
    name: base-agent-java
  profiles:
    active: prod
  
  # 数据源配置（通过环境变量覆盖）
  datasource:
    url: jdbc:postgresql://localhost:5432/baseagent
    username: baseagent
    password: ${POSTGRES_PASSWORD}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      idle-timeout: 300000
      connection-timeout: 20000
      max-lifetime: 1200000
  
  # JPA 配置
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect
        format_sql: false
        jdbc:
          batch_size: 25
        order_inserts: true
        order_updates: true
  
  # 优雅关闭
  lifecycle:
    timeout-per-shutdown-phase: 30s

# Spring AI 配置
spring.ai:
  openai:
    api-key: ${OPENAI_API_KEY:}
    base-url: ${OPENAI_BASE_URL:https://api.openai.com}
    chat:
      options:
        model: ${OPENAI_MODEL:gpt-4o-mini}
        temperature: 0.7

# Agent 配置
agent:
  workspace: /app/data
  systems-dir: /app/systems
  default-risk-threshold: high
  http-connect-timeout-ms: 5000
  http-read-timeout-ms: 30000
  api-key: ${AGENT_API_KEY:}

# Planner 配置
planner:
  llm:
    enabled: ${PLANNER_LLM_ENABLED:true}
    timeout-seconds: 60
    max-retries: 3
    fallback-on-error: true
    max-steps: 20

# 监控配置
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
  endpoint:
    health:
      show-details: when_authorized
      probes:
        enabled: true
  metrics:
    export:
      prometheus:
        enabled: true
    tags:
      application: base-agent-java

# 日志配置
logging:
  level:
    com.baseagent: INFO
    org.springframework.ai: WARN
    org.springframework.security: WARN
  file:
    name: /app/logs/base-agent.log
  logback:
    rollingpolicy:
      max-file-size: 100MB
      max-history: 30
      total-size-cap: 1GB
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"
    file: "%d{yyyy-MM-dd HH:mm:ss} [%thread] %-5level %logger{36} - %msg%n"

# 安全配置
security:
  require-ssl: false  # 如果使用Nginx SSL终止，设为false
```

---

## 4. PostgreSQL 数据库配置

### 4.1 数据库初始化脚本

```sql
-- 文件: scripts/init-db.sql
-- 数据库初始化脚本

-- 创建扩展
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 创建应用用户（如果不存在）
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = 'baseagent_app') THEN
        CREATE ROLE baseagent_app WITH LOGIN PASSWORD 'app_password_here';
    END IF;
END
$$;

-- 授权
GRANT CONNECT ON DATABASE baseagent TO baseagent_app;
GRANT USAGE ON SCHEMA public TO baseagent_app;
GRANT CREATE ON SCHEMA public TO baseagent_app;

-- 创建审计日志表（可选）
CREATE TABLE IF NOT EXISTS audit_log (
    id BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(50) NOT NULL,
    user_id VARCHAR(100),
    run_id VARCHAR(50),
    action VARCHAR(100),
    details JSONB,
    ip_address VARCHAR(45),
    user_agent TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_log_created_at ON audit_log(created_at);
CREATE INDEX idx_audit_log_event_type ON audit_log(event_type);
CREATE INDEX idx_audit_log_run_id ON audit_log(run_id);

-- 创建系统配置表
CREATE TABLE IF NOT EXISTS system_config (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(100) UNIQUE NOT NULL,
    config_value TEXT,
    description TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 插入默认配置
INSERT INTO system_config (config_key, config_value, description) VALUES
('system.version', '1.0.0', '系统版本'),
('system.name', 'Base Agent Java', '系统名称'),
('maintenance.mode', 'false', '维护模式'),
('max.concurrent.runs', '10', '最大并发运行数')
ON CONFLICT (config_key) DO NOTHING;

-- 创建备份函数
CREATE OR REPLACE FUNCTION create_backup_tables()
RETURNS void AS $$
BEGIN
    -- 这里可以添加备份逻辑
    RAISE NOTICE 'Backup function placeholder';
END;
$$ LANGUAGE plpgsql;
```

### 4.2 数据库备份脚本

```bash
#!/bin/bash
# 文件: scripts/backup.sh
# 数据库备份脚本

set -e

# 配置
BACKUP_DIR="/opt/base-agent/backup"
DATE=$(date +%Y%m%d_%H%M%S)
BACKUP_FILE="baseagent_backup_${DATE}.sql.gz"
RETENTION_DAYS=30

# 加载环境变量
source /opt/base-agent/.env

# 创建备份目录
mkdir -p ${BACKUP_DIR}

# 执行备份
echo "Starting backup at $(date)"
docker exec base-agent-postgres pg_dump -U ${POSTGRES_USER} -d ${POSTGRES_DB} | gzip > ${BACKUP_DIR}/${BACKUP_FILE}

# 验证备份
if [ -f "${BACKUP_DIR}/${BACKUP_FILE}" ]; then
    echo "Backup completed: ${BACKUP_FILE}"
    echo "Backup size: $(du -h ${BACKUP_DIR}/${BACKUP_FILE} | cut -f1)"
else
    echo "Backup failed!"
    exit 1
fi

# 清理旧备份
find ${BACKUP_DIR} -name "baseagent_backup_*.sql.gz" -mtime +${RETENTION_DAYS} -delete
echo "Old backups cleaned (retention: ${RETENTION_DAYS} days)"

# 记录备份日志
echo "$(date) - Backup completed: ${BACKUP_FILE}" >> ${BACKUP_DIR}/backup.log
```

### 4.3 数据库恢复脚本

```bash
#!/bin/bash
# 文件: scripts/restore.sh
# 数据库恢复脚本

set -e

# 检查参数
if [ $# -eq 0 ]; then
    echo "Usage: $0 <backup_file>"
    echo "Available backups:"
    ls -lh /opt/base-agent/backup/baseagent_backup_*.sql.gz 2>/dev/null || echo "No backups found"
    exit 1
fi

BACKUP_FILE=$1
BACKUP_DIR="/opt/base-agent/backup"

# 加载环境变量
source /opt/base-agent/.env

# 检查备份文件
if [ ! -f "${BACKUP_DIR}/${BACKUP_FILE}" ]; then
    echo "Backup file not found: ${BACKUP_FILE}"
    exit 1
fi

# 确认恢复
echo "WARNING: This will restore the database from backup."
echo "Backup file: ${BACKUP_FILE}"
echo "Current data will be overwritten!"
read -p "Are you sure? (yes/no): " confirm

if [ "$confirm" != "yes" ]; then
    echo "Restore cancelled."
    exit 0
fi

# 停止应用
echo "Stopping application..."
docker-compose stop base-agent

# 恢复数据库
echo "Restoring database..."
gunzip -c ${BACKUP_DIR}/${BACKUP_FILE} | docker exec -i base-agent-postgres psql -U ${POSTGRES_USER} -d ${POSTGRES_DB}

# 启动应用
echo "Starting application..."
docker-compose start base-agent

echo "Restore completed successfully!"
```

---

## 5. Nginx 配置

### 5.1 基础配置

```nginx
# 文件: config/nginx.conf
user nginx;
worker_processes auto;
error_log /var/log/nginx/error.log warn;
pid /var/run/nginx.pid;

events {
    worker_connections 1024;
    use epoll;
    multi_accept on;
}

http {
    include /etc/nginx/mime.types;
    default_type application/octet-stream;

    # 日志格式
    log_format main '$remote_addr - $remote_user [$time_local] "$request" '
                    '$status $body_bytes_sent "$http_referer" '
                    '"$http_user_agent" "$http_x_forwarded_for" '
                    'rt=$request_time uct="$upstream_connect_time"';

    access_log /var/log/nginx/access.log main;

    # 性能优化
    sendfile on;
    tcp_nopush on;
    tcp_nodelay on;
    keepalive_timeout 65;
    types_hash_max_size 2048;
    client_max_body_size 50m;

    # Gzip压缩
    gzip on;
    gzip_vary on;
    gzip_min_length 1024;
    gzip_types text/plain text/css text/xml text/javascript 
               application/javascript application/xml+rss application/json;

    # 上游服务器
    upstream base_agent_backend {
        server base-agent:9000;
        keepalive 32;
    }

    # HTTP重定向到HTTPS
    server {
        listen 80;
        server_name your-domain.com;  # 替换为你的域名
        
        # Let's Encrypt验证
        location /.well-known/acme-challenge/ {
            root /var/www/certbot;
        }
        
        # 重定向到HTTPS
        location / {
            return 301 https://$server_name$request_uri;
        }
    }

    # HTTPS配置
    server {
        listen 443 ssl http2;
        server_name your-domain.com;  # 替换为你的域名

        # SSL证书（Let's Encrypt）
        ssl_certificate /etc/letsencrypt/live/your-domain.com/fullchain.pem;
        ssl_certificate_key /etc/letsencrypt/live/your-domain.com/privkey.pem;
        
        # SSL优化
        ssl_protocols TLSv1.2 TLSv1.3;
        ssl_ciphers ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384;
        ssl_prefer_server_ciphers off;
        ssl_session_cache shared:SSL:10m;
        ssl_session_timeout 10m;

        # 安全头
        add_header X-Frame-Options DENY;
        add_header X-Content-Type-Options nosniff;
        add_header X-XSS-Protection "1; mode=block";
        add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;

        # 代理设置
        location / {
            proxy_pass http://base_agent_backend;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
            
            # 超时设置
            proxy_connect_timeout 60s;
            proxy_send_timeout 60s;
            proxy_read_timeout 60s;
            
            # WebSocket支持（如果需要）
            proxy_http_version 1.1;
            proxy_set_header Upgrade $http_upgrade;
            proxy_set_header Connection "upgrade";
        }

        # 健康检查端点（不记录日志）
        location /actuator/health {
            proxy_pass http://base_agent_backend;
            access_log off;
        }

        # 静态文件缓存
        location ~* \.(jpg|jpeg|png|gif|ico|css|js)$ {
            expires 1y;
            add_header Cache-Control "public, immutable";
        }
    }
}
```

### 5.2 获取SSL证书

```bash
# 安装Certbot
sudo apt install -y certbot python3-certbot-nginx

# 获取证书
sudo certbot --nginx -d your-domain.com

# 自动续期
sudo crontab -e
# 添加以下行：
# 0 12 * * * /usr/bin/certbot renew --quiet
```

---

## 6. 监控配置

### 6.1 Prometheus配置

```yaml
# 文件: config/prometheus.yml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  # - "alert.rules.yml"

scrape_configs:
  # Base Agent 应用监控
  - job_name: 'base-agent'
    static_configs:
      - targets: ['base-agent:9000']
    metrics_path: '/actuator/prometheus'
    scrape_interval: 10s
    scrape_timeout: 5s
    
  # PostgreSQL 监控
  - job_name: 'postgres'
    static_configs:
      - targets: ['postgres-exporter:9187']
    
  # Nginx 监控
  - job_name: 'nginx'
    static_configs:
      - targets: ['nginx-exporter:9113']

  # 服务器监控
  - job_name: 'node'
    static_configs:
      - targets: ['node-exporter:9100']
```

### 6.2 Grafana仪表板配置

```json
{
  "dashboard": {
    "title": "Base Agent Java 监控",
    "panels": [
      {
        "title": "运行状态",
        "type": "stat",
        "targets": [{
          "expr": "up{job=\"base-agent\"}",
          "legendFormat": "状态"
        }]
      },
      {
        "title": "运行总数",
        "type": "graph",
        "targets": [{
          "expr": "rate(agent_runs_total[5m])",
          "legendFormat": "运行速率"
        }]
      },
      {
        "title": "运行时长",
        "type": "graph",
        "targets": [{
          "expr": "histogram_quantile(0.95, rate(agent_run_duration_seconds_bucket[5m]))",
          "legendFormat": "P95运行时长"
        }]
      },
      {
        "title": "LLM调用",
        "type": "graph",
        "targets": [{
          "expr": "rate(agent_llm_calls_total[5m])",
          "legendFormat": "LLM调用速率"
        }]
      }
    ]
  }
}
```

---

## 7. 部署步骤

### 7.1 首次部署

```bash
# 1. 创建项目目录
sudo mkdir -p /opt/base-agent
sudo chown $USER:$USER /opt/base-agent
cd /opt/base-agent

# 2. 克隆代码
git clone https://github.com/your-username/base-agent-java.git .
# 或者上传代码文件

# 3. 创建必要目录
mkdir -p data/{postgres,agent,logs,prometheus,grafana} backup systems scripts

# 4. 配置环境变量
cp .env.example .env
vim .env  # 编辑配置

# 5. 配置应用
cp config/application.yml.example config/application.yml
vim config/application.yml  # 根据需要调整

# 6. 构建并启动
docker-compose build
docker-compose up -d

# 7. 检查状态
docker-compose ps
docker-compose logs -f base-agent

# 8. 验证部署
curl http://localhost:9000/actuator/health
```

### 7.2 更新部署

```bash
# 1. 拉取最新代码
git pull origin main

# 2. 重新构建
docker-compose build base-agent

# 3. 重启服务
docker-compose up -d base-agent

# 4. 检查日志
docker-compose logs -f base-agent
```

### 7.3 常用运维命令

```bash
# 查看服务状态
docker-compose ps

# 查看日志
docker-compose logs -f base-agent
docker-compose logs -f postgres

# 重启服务
docker-compose restart base-agent

# 停止所有服务
docker-compose down

# 备份数据库
./scripts/backup.sh

# 恢复数据库
./scripts/restore.sh baseagent_backup_20260314_120000.sql.gz

# 进入容器
docker exec -it base-agent-app sh
docker exec -it base-agent-postgres psql -U baseagent

# 监控资源使用
docker stats
```

---

## 8. 安全配置

### 8.1 防火墙配置

```bash
# 安装UFW
sudo apt install -y ufw

# 配置规则
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow ssh
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp

# 启用防火墙
sudo ufw enable

# 查看状态
sudo ufw status verbose
```

### 8.2 Docker安全配置

```yaml
# 在docker-compose.yml中添加安全配置
services:
  base-agent:
    security_opt:
      - no-new-privileges:true
    read_only: true
    tmpfs:
      - /tmp
    cap_drop:
      - ALL
    cap_add:
      - NET_BIND_SERVICE
```

### 8.3 数据库安全

```sql
-- 限制数据库访问
ALTER USER baseagent WITH PASSWORD 'strong_password_here';

-- 创建只读用户（用于监控）
CREATE USER baseagent_readonly WITH PASSWORD 'readonly_password';
GRANT CONNECT ON DATABASE baseagent TO baseagent_readonly;
GRANT USAGE ON SCHEMA public TO baseagent_readonly;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO baseagent_readonly;
```

---

## 9. 性能优化

### 9.1 JVM优化

```dockerfile
# 在Dockerfile中优化JVM参数
ENTRYPOINT ["java", \
    "-XX:+UseContainerSupport", \
    "-XX:MaxRAMPercentage=75.0", \
    "-XX:InitialRAMPercentage=50.0", \
    "-XX:+UseG1GC", \
    "-XX:MaxGCPauseMillis=200", \
    "-XX:+ParallelRefProcEnabled", \
    "-XX:+HeapDumpOnOutOfMemoryError", \
    "-XX:HeapDumpPath=/app/logs/heapdump.hprof", \
    "-Djava.security.egd=file:/dev/./urandom", \
    "-Dspring.config.additional-location=file:/app/config/", \
    "-jar", "app.jar"]
```

### 9.2 数据库优化

```sql
-- PostgreSQL性能优化
ALTER SYSTEM SET shared_buffers = '256MB';
ALTER SYSTEM SET effective_cache_size = '1GB';
ALTER SYSTEM SET maintenance_work_mem = '64MB';
ALTER SYSTEM SET checkpoint_completion_target = 0.9;
ALTER SYSTEM SET wal_buffers = '16MB';
ALTER SYSTEM SET default_statistics_target = 100;
ALTER SYSTEM SET random_page_cost = 1.1;
ALTER SYSTEM SET effective_io_concurrency = 200;

-- 重启PostgreSQL使配置生效
SELECT pg_reload_conf();
```

### 9.3 应用层优化

```yaml
# application.yml 性能优化
spring:
  jpa:
    properties:
      hibernate:
        jdbc:
          batch_size: 50
        order_inserts: true
        order_updates: true
        query.in_clause_parameter_padding: true
    open-in-view: false
  
  datasource:
    hikari:
      maximum-pool-size: 30
      minimum-idle: 10
      connection-timeout: 30000
      idle-timeout: 600000
      max-lifetime: 1800000
```

---

## 10. 故障排除

### 10.1 常见问题

#### 问题1：应用无法启动
```bash
# 检查日志
docker-compose logs base-agent

# 常见原因：
# 1. 数据库连接失败
# 2. 端口冲突
# 3. 配置错误
```

#### 问题2：数据库连接失败
```bash
# 检查PostgreSQL状态
docker-compose logs postgres

# 测试连接
docker exec -it base-agent-postgres psql -U baseagent -d baseagent -c "SELECT 1;"
```

#### 问题3：内存不足
```bash
# 检查内存使用
docker stats

# 调整JVM参数
# 在Dockerfile中减少MaxRAMPercentage
```

### 10.2 健康检查脚本

```bash
#!/bin/bash
# 文件: scripts/health-check.sh
# 健康检查脚本

set -e

# 检查应用健康
echo "Checking application health..."
APP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:9000/actuator/health)
if [ "$APP_STATUS" = "200" ]; then
    echo "✅ Application is healthy"
else
    echo "❌ Application is unhealthy (HTTP $APP_STATUS)"
    exit 1
fi

# 检查数据库连接
echo "Checking database connection..."
DB_STATUS=$(docker exec base-agent-postgres pg_isready -U baseagent)
if echo "$DB_STATUS" | grep -q "accepting connections"; then
    echo "✅ Database is healthy"
else
    echo "❌ Database is unhealthy"
    exit 1
fi

# 检查磁盘空间
echo "Checking disk space..."
DISK_USAGE=$(df -h /opt/base-agent | tail -1 | awk '{print $5}' | sed 's/%//')
if [ "$DISK_USAGE" -lt 90 ]; then
    echo "✅ Disk space is OK ($DISK_USAGE% used)"
else
    echo "⚠️ Disk space is low ($DISK_USAGE% used)"
fi

# 检查内存使用
echo "Checking memory usage..."
MEM_USAGE=$(free | grep Mem | awk '{printf "%.0f", $3/$2 * 100.0}')
if [ "$MEM_USAGE" -lt 90 ]; then
    echo "✅ Memory usage is OK ($MEM_USAGE% used)"
else
    echo "⚠️ Memory usage is high ($MEM_USAGE% used)"
fi

echo "Health check completed!"
```

---

## 11. 开发指南

### 11.1 本地开发环境

```bash
# 1. 克隆代码
git clone https://github.com/your-username/base-agent-java.git
cd base-agent-java

# 2. 启动PostgreSQL（使用Docker）
docker run -d \
  --name base-agent-dev-postgres \
  -e POSTGRES_DB=baseagent \
  -e POSTGRES_USER=baseagent \
  -e POSTGRES_PASSWORD=devpassword \
  -p 5432:5432 \
  postgres:16-alpine

# 3. 配置环境变量
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/baseagent
export SPRING_DATASOURCE_USERNAME=baseagent
export SPRING_DATASOURCE_PASSWORD=devpassword
export AGENT_API_KEY=dev-api-key

# 4. 运行应用
mvn spring-boot:run

# 5. 或者使用IDE运行
# 导入项目到IntelliJ IDEA或VS Code
# 运行BaseAgentApplication.java
```

### 11.2 测试

```bash
# 运行所有测试
mvn test

# 运行特定测试
mvn test -Dtest=ExecutionServiceTest

# 生成测试报告
mvn test jacoco:report
# 报告位于 target/site/jacoco/index.html
```

### 11.3 代码规范

```bash
# 安装代码格式化工具
mvn spotless:apply

# 检查代码质量
mvn checkstyle:check

# 运行静态分析
mvn pmd:check
```

---

## 12. 备份与恢复策略

### 12.1 备份策略

| 备份类型 | 频率 | 保留时间 | 存储位置 |
|----------|------|----------|----------|
| **完整备份** | 每天 | 30天 | 本地 + 远程 |
| **增量备份** | 每小时 | 7天 | 本地 |
| **日志备份** | 实时 | 90天 | 远程存储 |

### 12.2 自动备份配置

```bash
# 添加到crontab
# 每天凌晨2点执行完整备份
0 2 * * * /opt/base-agent/scripts/backup.sh >> /opt/base-agent/backup/cron.log 2>&1

# 每小时执行增量备份（如果需要）
0 * * * * /opt/base-agent/scripts/incremental-backup.sh >> /opt/base-agent/backup/cron.log 2>&1
```

### 12.3 灾难恢复计划

1. **数据丢失恢复**
   ```bash
   # 1. 停止应用
   docker-compose down
   
   # 2. 恢复数据库
   ./scripts/restore.sh latest_backup.sql.gz
   
   # 3. 启动应用
   docker-compose up -d
   ```

2. **服务器故障恢复**
   ```bash
   # 1. 在新服务器上安装Docker
   # 2. 克隆代码和配置
   # 3. 恢复数据
   # 4. 启动服务
   ```

---

## 13. 开源准备

### 13.1 文档完善

- [x] README.md - 项目介绍
- [x] DEPLOYMENT_GUIDE.md - 部署指南（本文档）
- [ ] API文档 - Swagger/OpenAPI
- [ ] 贡献指南 - CONTRIBUTING.md
- [ ] 行为准则 - CODE_OF_CONDUCT.md
- [ ] 许可证 - LICENSE

### 13.2 代码质量

- [x] 单元测试覆盖
- [x] 代码格式化
- [ ] 静态分析
- [ ] 安全扫描
- [ ] 性能测试

### 13.3 社区建设

- [ ] GitHub Issues模板
- [ ] Pull Request模板
- [ ] 讨论区设置
- [ ] 示例项目

---

## 14. 总结

### 14.1 部署清单

- [ ] 服务器准备（2核4G以上）
- [ ] Docker和Docker Compose安装
- [ ] 项目代码部署
- [ ] 环境变量配置
- [ ] 数据库初始化
- [ ] SSL证书配置
- [ ] 监控系统部署
- [ ] 备份策略配置
- [ ] 安全加固
- [ ] 性能优化

### 14.2 预计部署时间

| 步骤 | 时间 | 说明 |
|------|------|------|
| 环境准备 | 1小时 | 服务器配置、软件安装 |
| 应用部署 | 2小时 | 代码部署、配置调整 |
| 数据库配置 | 1小时 | PostgreSQL设置、初始化 |
| 监控部署 | 1小时 | Prometheus、Grafana |
| 安全配置 | 1小时 | 防火墙、SSL、权限 |
| 测试验证 | 1小时 | 功能测试、性能测试 |
| **总计** | **7小时** | 包括学习和调试时间 |

### 14.3 后续优化建议

1. **短期（1-2周）**
   - 完善监控告警
   - 优化数据库查询
   - 添加更多单元测试

2. **中期（1-2个月）**
   - 实现多租户支持
   - 添加工作流引擎
   - 性能优化和压力测试

3. **长期（3-6个月）**
   - 插件系统开发
   - 社区建设
   - 企业级功能完善

---

**文档版本**: 1.0  
**最后更新**: 2026-03-14  
**适用版本**: Base Agent Java 1.0.0-SNAPSHOT