#!/bin/bash
# Base Agent Java 健康检查脚本
# 文件: scripts/health-check.sh

set -e

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 配置
APP_URL="http://localhost:9000"
HEALTH_ENDPOINT="/actuator/health"
TIMEOUT=10
LOG_FILE="/opt/base-agent/data/logs/health-check.log"

# 日志函数
log_info() {
    echo -e "${GREEN}[INFO]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a ${LOG_FILE}
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a ${LOG_FILE}
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $(date '+%Y-%m-%d %H:%M:%S') - $1" | tee -a ${LOG_FILE}
}

log_header() {
    echo -e "${BLUE}=== $1 ===${NC}"
}

# 检查应用健康
check_app_health() {
    log_header "检查应用健康状态"
    
    # 检查HTTP状态码
    HTTP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" --connect-timeout ${TIMEOUT} ${APP_URL}${HEALTH_ENDPOINT})
    
    if [ "$HTTP_STATUS" = "200" ]; then
        log_info "✅ 应用健康检查通过 (HTTP $HTTP_STATUS)"
        
        # 获取详细健康信息
        HEALTH_INFO=$(curl -s --connect-timeout ${TIMEOUT} ${APP_URL}${HEALTH_ENDPOINT})
        if echo "$HEALTH_INFO" | grep -q '"status":"UP"'; then
            log_info "✅ 应用状态: UP"
        else
            log_warn "⚠️ 应用状态异常: $HEALTH_INFO"
        fi
    else
        log_error "❌ 应用健康检查失败 (HTTP $HTTP_STATUS)"
        return 1
    fi
}

# 检查数据库连接
check_database() {
    log_header "检查数据库连接"
    
    if docker exec base-agent-postgres pg_isready -U baseagent > /dev/null 2>&1; then
        log_info "✅ 数据库连接正常"
        
        # 检查数据库大小
        DB_SIZE=$(docker exec base-agent-postgres psql -U baseagent -d baseagent -t -c "SELECT pg_size_pretty(pg_database_size('baseagent'));" 2>/dev/null | tr -d ' ')
        if [ -n "$DB_SIZE" ]; then
            log_info "📊 数据库大小: $DB_SIZE"
        fi
        
        # 检查活动连接数
        ACTIVE_CONNECTIONS=$(docker exec base-agent-postgres psql -U baseagent -d baseagent -t -c "SELECT count(*) FROM pg_stat_activity WHERE state = 'active';" 2>/dev/null | tr -d ' ')
        if [ -n "$ACTIVE_CONNECTIONS" ]; then
            log_info "🔗 活动连接数: $ACTIVE_CONNECTIONS"
        fi
    else
        log_error "❌ 数据库连接失败"
        return 1
    fi
}

# 检查磁盘空间
check_disk_space() {
    log_header "检查磁盘空间"
    
    # 检查应用目录
    DISK_USAGE=$(df -h /opt/base-agent | tail -1 | awk '{print $5}' | sed 's/%//')
    DISK_AVAIL=$(df -h /opt/base-agent | tail -1 | awk '{print $4}')
    
    if [ "$DISK_USAGE" -lt 80 ]; then
        log_info "✅ 磁盘空间充足 (已用 ${DISK_USAGE}%, 可用 ${DISK_AVAIL})"
    elif [ "$DISK_USAGE" -lt 90 ]; then
        log_warn "⚠️ 磁盘空间不足 (已用 ${DISK_USAGE}%, 可用 ${DISK_AVAIL})"
    else
        log_error "❌ 磁盘空间严重不足 (已用 ${DISK_USAGE}%, 可用 ${DISK_AVAIL})"
        return 1
    fi
    
    # 检查备份目录
    if [ -d "/opt/base-agent/backup" ]; then
        BACKUP_SIZE=$(du -sh /opt/base-agent/backup 2>/dev/null | cut -f1)
        log_info "📦 备份目录大小: $BACKUP_SIZE"
    fi
}

# 检查内存使用
check_memory() {
    log_header "检查内存使用"
    
    # 获取内存信息
    MEM_TOTAL=$(free -m | grep Mem | awk '{print $2}')
    MEM_USED=$(free -m | grep Mem | awk '{print $3}')
    MEM_USAGE=$((MEM_USED * 100 / MEM_TOTAL))
    
    if [ "$MEM_USAGE" -lt 80 ]; then
        log_info "✅ 内存使用正常 (已用 ${MEM_USAGE}%, ${MEM_USED}MB/${MEM_TOTAL}MB)"
    elif [ "$MEM_USAGE" -lt 90 ]; then
        log_warn "⚠️ 内存使用较高 (已用 ${MEM_USAGE}%, ${MEM_USED}MB/${MEM_TOTAL}MB)"
    else
        log_error "❌ 内存使用过高 (已用 ${MEM_USAGE}%, ${MEM_USED}MB/${MEM_TOTAL}MB)"
        return 1
    fi
    
    # 检查Docker容器内存
    if command -v docker &> /dev/null; then
        CONTAINER_MEM=$(docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}" | grep base-agent)
        if [ -n "$CONTAINER_MEM" ]; then
            log_info "🐳 容器内存使用:"
            echo "$CONTAINER_MEM" | while read line; do
                log_info "   $line"
            done
        fi
    fi
}

# 检查CPU使用
check_cpu() {
    log_header "检查CPU使用"
    
    # 获取CPU使用率
    CPU_USAGE=$(top -bn1 | grep "Cpu(s)" | awk '{print $2}' | cut -d'%' -f1)
    
    if [ $(echo "$CPU_USAGE < 80" | bc) -eq 1 ]; then
        log_info "✅ CPU使用正常 (已用 ${CPU_USAGE}%)"
    elif [ $(echo "$CPU_USAGE < 90" | bc) -eq 1 ]; then
        log_warn "⚠️ CPU使用较高 (已用 ${CPU_USAGE}%)"
    else
        log_error "❌ CPU使用过高 (已用 ${CPU_USAGE}%)"
        return 1
    fi
}

# 检查Docker容器状态
check_docker_containers() {
    log_header "检查Docker容器状态"
    
    if ! command -v docker &> /dev/null; then
        log_warn "⚠️ Docker未安装"
        return 0
    fi
    
    # 检查容器状态
    CONTAINERS=("base-agent-app" "base-agent-postgres")
    
    for container in "${CONTAINERS[@]}"; do
        if docker ps --format "table {{.Names}}" | grep -q "$container"; then
            STATUS=$(docker inspect --format='{{.State.Status}}' $container 2>/dev/null)
            UPTIME=$(docker inspect --format='{{.State.StartedAt}}' $container 2>/dev/null | cut -d'T' -f1)
            
            if [ "$STATUS" = "running" ]; then
                log_info "✅ 容器 $container 运行中 (启动于 $UPTIME)"
            else
                log_error "❌ 容器 $container 状态异常: $STATUS"
                return 1
            fi
        else
            log_error "❌ 容器 $container 未运行"
            return 1
        fi
    done
}

# 检查日志文件
check_logs() {
    log_header "检查日志文件"
    
    LOG_DIR="/opt/base-agent/data/logs"
    
    if [ -d "$LOG_DIR" ]; then
        # 检查日志文件大小
        LOG_SIZE=$(du -sh $LOG_DIR 2>/dev/null | cut -f1)
        log_info "📁 日志目录大小: $LOG_SIZE"
        
        # 检查最近的错误日志
        ERROR_COUNT=$(find $LOG_DIR -name "*.log" -mtime -1 -exec grep -l "ERROR" {} \; 2>/dev/null | wc -l)
        if [ "$ERROR_COUNT" -gt 0 ]; then
            log_warn "⚠️ 最近24小时有 $ERROR_COUNT 个日志文件包含ERROR"
            
            # 显示最近的错误
            RECENT_ERROR=$(find $LOG_DIR -name "*.log" -mtime -1 -exec grep -h "ERROR" {} \; 2>/dev/null | tail -1)
            if [ -n "$RECENT_ERROR" ]; then
                log_warn "最近错误: $RECENT_ERROR"
            fi
        else
            log_info "✅ 最近24小时无错误日志"
        fi
    else
        log_warn "⚠️ 日志目录不存在: $LOG_DIR"
    fi
}

# 检查网络连接
check_network() {
    log_header "检查网络连接"
    
    # 检查端口监听
    if netstat -tuln 2>/dev/null | grep -q ":9000 "; then
        log_info "✅ 端口9000正在监听"
    else
        log_error "❌ 端口9000未监听"
        return 1
    fi
    
    # 检查外部连接（可选）
    if curl -s --connect-timeout 5 https://api.openai.com > /dev/null 2>&1; then
        log_info "✅ OpenAI API连接正常"
    else
        log_warn "⚠️ OpenAI API连接失败（可能未配置API密钥）"
    fi
}

# 检查备份状态
check_backup() {
    log_header "检查备份状态"
    
    BACKUP_DIR="/opt/base-agent/backup"
    
    if [ -d "$BACKUP_DIR" ]; then
        # 检查最近备份
        LATEST_BACKUP=$(find $BACKUP_DIR -name "baseagent_backup_*.sql.gz" -type f -printf '%T@ %p\n' 2>/dev/null | sort -nr | head -1 | cut -d' ' -f2-)
        
        if [ -n "$LATEST_BACKUP" ]; then
            BACKUP_TIME=$(stat -c %y "$LATEST_BACKUP" 2>/dev/null | cut -d'.' -f1)
            BACKUP_SIZE=$(du -h "$LATEST_BACKUP" 2>/dev/null | cut -f1)
            BACKUP_AGE=$(( ($(date +%s) - $(stat -c %Y "$LATEST_BACKUP" 2>/dev/null)) / 3600 ))
            
            log_info "📦 最新备份: $(basename $LATEST_BACKUP)"
            log_info "⏰ 备份时间: $BACKUP_TIME"
            log_info "📊 备份大小: $BACKUP_SIZE"
            log_info "⏳ 备份年龄: ${BACKUP_AGE}小时"
            
            if [ "$BACKUP_AGE" -lt 24 ]; then
                log_info "✅ 备份状态正常"
            elif [ "$BACKUP_AGE" -lt 48 ]; then
                log_warn "⚠️ 备份超过24小时"
            else
                log_error "❌ 备份超过48小时"
                return 1
            fi
        else
            log_warn "⚠️ 未找到备份文件"
        fi
    else
        log_warn "⚠️ 备份目录不存在"
    fi
}

# 生成健康报告
generate_report() {
    log_header "健康检查报告"
    
    REPORT_FILE="/opt/base-agent/data/logs/health-report-$(date +%Y%m%d_%H%M%S).txt"
    
    {
        echo "Base Agent Java 健康检查报告"
        echo "生成时间: $(date '+%Y-%m-%d %H:%M:%S')"
        echo "========================================"
        echo ""
        
        # 系统信息
        echo "系统信息:"
        echo "  主机名: $(hostname)"
        echo "  操作系统: $(uname -s) $(uname -r)"
        echo "  系统负载: $(uptime | awk -F'load average:' '{print $2}')"
        echo ""
        
        # 应用信息
        echo "应用信息:"
        echo "  应用URL: $APP_URL"
        echo "  健康端点: $HEALTH_ENDPOINT"
        echo ""
        
        # 检查结果
        echo "检查结果:"
        echo "  应用健康: $(curl -s -o /dev/null -w "%{http_code}" --connect-timeout ${TIMEOUT} ${APP_URL}${HEALTH_ENDPOINT})"
        echo "  数据库连接: $(docker exec base-agent-postgres pg_isready -U baseagent 2>/dev/null && echo "正常" || echo "异常")"
        echo "  磁盘使用: $(df -h /opt/base-agent | tail -1 | awk '{print $5}')"
        echo "  内存使用: $(free -m | grep Mem | awk '{printf "%.1f%%", $3/$2*100}')"
        echo ""
        
        # 建议
        echo "建议:"
        echo "  1. 定期检查日志文件"
        echo "  2. 监控磁盘空间使用"
        echo "  3. 验证备份完整性"
        echo "  4. 更新安全补丁"
        
    } > "$REPORT_FILE"
    
    log_info "📄 健康报告已生成: $REPORT_FILE"
}

# 主函数
main() {
    echo ""
    log_header "Base Agent Java 健康检查"
    echo ""
    
    # 初始化错误计数
    ERROR_COUNT=0
    
    # 执行各项检查
    check_app_health || ((ERROR_COUNT++))
    echo ""
    
    check_database || ((ERROR_COUNT++))
    echo ""
    
    check_disk_space || ((ERROR_COUNT++))
    echo ""
    
    check_memory || ((ERROR_COUNT++))
    echo ""
    
    check_cpu || ((ERROR_COUNT++))
    echo ""
    
    check_docker_containers || ((ERROR_COUNT++))
    echo ""
    
    check_logs || ((ERROR_COUNT++))
    echo ""
    
    check_network || ((ERROR_COUNT++))
    echo ""
    
    check_backup || ((ERROR_COUNT++))
    echo ""
    
    # 生成报告
    generate_report
    echo ""
    
    # 总结
    log_header "检查总结"
    if [ $ERROR_COUNT -eq 0 ]; then
        log_info "🎉 所有检查通过！系统运行正常。"
        exit 0
    else
        log_error "❌ 发现 $ERROR_COUNT 个问题，请检查上述错误信息。"
        exit 1
    fi
}

# 执行主函数
main "$@"