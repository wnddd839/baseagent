#!/bin/bash
# Base Agent Java 数据库备份脚本
# 文件: scripts/backup.sh

set -e

# 配置
BACKUP_DIR="/opt/base-agent/backup"
DATE=$(date +%Y%m%d_%H%M%S)
BACKUP_FILE="baseagent_backup_${DATE}.sql.gz"
RETENTION_DAYS=30
LOG_FILE="${BACKUP_DIR}/backup.log"

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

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

# 检查是否在正确的目录
if [ ! -f "docker-compose.yml" ]; then
    log_error "请在项目根目录运行此脚本"
    exit 1
fi

# 加载环境变量
if [ -f ".env" ]; then
    source .env
else
    log_error ".env 文件不存在"
    exit 1
fi

# 检查必要的环境变量
if [ -z "${POSTGRES_USER}" ] || [ -z "${POSTGRES_DB}" ]; then
    log_error "环境变量 POSTGRES_USER 或 POSTGRES_DB 未设置"
    exit 1
fi

# 创建备份目录
mkdir -p ${BACKUP_DIR}

# 检查PostgreSQL容器是否运行
if ! docker ps | grep -q "base-agent-postgres"; then
    log_error "PostgreSQL容器未运行"
    exit 1
fi

log_info "开始数据库备份..."
log_info "备份文件: ${BACKUP_FILE}"

# 执行备份
if docker exec base-agent-postgres pg_dump -U ${POSTGRES_USER} -d ${POSTGRES_DB} --clean --if-exists | gzip > ${BACKUP_DIR}/${BACKUP_FILE}; then
    # 验证备份文件
    if [ -f "${BACKUP_DIR}/${BACKUP_FILE}" ]; then
        BACKUP_SIZE=$(du -h ${BACKUP_DIR}/${BACKUP_FILE} | cut -f1)
        log_info "备份完成: ${BACKUP_FILE} (${BACKUP_SIZE})"
        
        # 验证备份文件完整性
        if gzip -t ${BACKUP_DIR}/${BACKUP_FILE} 2>/dev/null; then
            log_info "备份文件完整性验证通过"
        else
            log_error "备份文件损坏！"
            exit 1
        fi
    else
        log_error "备份文件创建失败"
        exit 1
    fi
else
    log_error "数据库备份失败"
    exit 1
fi

# 清理旧备份
log_info "清理 ${RETENTION_DAYS} 天前的旧备份..."
DELETED_COUNT=$(find ${BACKUP_DIR} -name "baseagent_backup_*.sql.gz" -mtime +${RETENTION_DAYS} -delete -print | wc -l)
if [ ${DELETED_COUNT} -gt 0 ]; then
    log_info "已删除 ${DELETED_COUNT} 个旧备份文件"
else
    log_info "没有需要删除的旧备份"
fi

# 显示备份统计
TOTAL_BACKUPS=$(find ${BACKUP_DIR} -name "baseagent_backup_*.sql.gz" | wc -l)
TOTAL_SIZE=$(du -sh ${BACKUP_DIR} | cut -f1)
log_info "备份统计: 共 ${TOTAL_BACKUPS} 个备份文件，总大小 ${TOTAL_SIZE}"

# 发送通知（可选）
if command -v mail &> /dev/null && [ -n "${BACKUP_EMAIL}" ]; then
    echo "数据库备份完成: ${BACKUP_FILE}" | mail -s "Base Agent 备份通知" ${BACKUP_EMAIL}
fi

log_info "备份流程完成"