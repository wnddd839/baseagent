-- Base Agent Java 数据库初始化脚本
-- 文件: scripts/init-db.sql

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

-- 创建清理旧数据的函数
CREATE OR REPLACE FUNCTION cleanup_old_data(retention_days INTEGER DEFAULT 90)
RETURNS INTEGER AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    -- 清理旧的运行记录（保留最近retention_days天的数据）
    DELETE FROM run_records 
    WHERE created_at < NOW() - INTERVAL '1 day' * retention_days
    AND status IN ('succeeded', 'failed', 'cancelled');
    
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    
    -- 清理相关的计划和步骤
    DELETE FROM execution_plans 
    WHERE run_id NOT IN (SELECT run_id FROM run_records);
    
    DELETE FROM plan_steps 
    WHERE plan_id NOT IN (SELECT plan_id FROM execution_plans);
    
    -- 清理旧的审批请求
    DELETE FROM approval_requests 
    WHERE run_id NOT IN (SELECT run_id FROM run_records);
    
    -- 清理旧的检查点
    DELETE FROM checkpoints 
    WHERE run_id NOT IN (SELECT run_id FROM run_records);
    
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;

-- 创建数据统计函数
CREATE OR REPLACE FUNCTION get_system_stats()
RETURNS TABLE (
    total_runs BIGINT,
    successful_runs BIGINT,
    failed_runs BIGINT,
    pending_runs BIGINT,
    avg_duration_seconds NUMERIC,
    total_llm_calls BIGINT
) AS $$
BEGIN
    RETURN QUERY
    SELECT 
        COUNT(*) as total_runs,
        COUNT(*) FILTER (WHERE status = 'succeeded') as successful_runs,
        COUNT(*) FILTER (WHERE status = 'failed') as failed_runs,
        COUNT(*) FILTER (WHERE status IN ('created', 'running', 'awaiting_approval')) as pending_runs,
        AVG(EXTRACT(EPOCH FROM (completed_at - started_at))) FILTER (WHERE completed_at IS NOT NULL) as avg_duration_seconds,
        (SELECT COUNT(*) FROM execution_events WHERE event_type LIKE 'LLM_%') as total_llm_calls
    FROM run_records;
END;
$$ LANGUAGE plpgsql;

-- 创建索引优化查询性能
CREATE INDEX IF NOT EXISTS idx_run_records_status ON run_records(status);
CREATE INDEX IF NOT EXISTS idx_run_records_created_at ON run_records(created_at);
CREATE INDEX IF NOT EXISTS idx_run_records_updated_at ON run_records(updated_at);
CREATE INDEX IF NOT EXISTS idx_execution_plans_run_id ON execution_plans(run_id);
CREATE INDEX IF NOT EXISTS idx_plan_steps_plan_id ON plan_steps(plan_id);
CREATE INDEX IF NOT EXISTS idx_approval_requests_run_id ON approval_requests(run_id);
CREATE INDEX IF NOT EXISTS idx_checkpoints_run_id ON checkpoints(run_id);
CREATE INDEX IF NOT EXISTS idx_execution_events_run_id ON execution_events(run_id);

-- 设置数据库参数优化
ALTER SYSTEM SET shared_buffers = '256MB';
ALTER SYSTEM SET effective_cache_size = '1GB';
ALTER SYSTEM SET maintenance_work_mem = '64MB';
ALTER SYSTEM SET checkpoint_completion_target = 0.9;
ALTER SYSTEM SET wal_buffers = '16MB';
ALTER SYSTEM SET default_statistics_target = 100;
ALTER SYSTEM SET random_page_cost = 1.1;
ALTER SYSTEM SET effective_io_concurrency = 200;
ALTER SYSTEM SET work_mem = '4MB';
ALTER SYSTEM SET huge_pages = 'try';
ALTER SYSTEM SET min_wal_size = '1GB';
ALTER SYSTEM SET max_wal_size = '4GB';

-- 重新加载配置
SELECT pg_reload_conf();

-- 输出初始化完成信息
DO $$
BEGIN
    RAISE NOTICE 'Base Agent Java database initialized successfully!';
    RAISE NOTICE 'Database: baseagent';
    RAISE NOTICE 'User: baseagent_app';
    RAISE NOTICE 'Extensions: uuid-ossp, pgcrypto';
    RAISE NOTICE 'Tables: audit_log, system_config';
    RAISE NOTICE 'Functions: cleanup_old_data, get_system_stats';
END $$;