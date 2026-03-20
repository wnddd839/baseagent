CREATE TABLE IF NOT EXISTS system_manifest (
    id VARCHAR(128) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    keywords_json TEXT,
    mode VARCHAR(32) NOT NULL,
    endpoint VARCHAR(1024),
    input_schema_json TEXT,
    output_schema_json TEXT,
    risk_level VARCHAR(32) NOT NULL,
    output_review_required BOOLEAN NOT NULL DEFAULT FALSE,
    startup_command TEXT,
    shutdown_command TEXT,
    timeout_seconds INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_system_manifest_name ON system_manifest(name);
CREATE INDEX IF NOT EXISTS idx_system_manifest_risk_level ON system_manifest(risk_level);
