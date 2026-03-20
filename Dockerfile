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