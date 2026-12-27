CREATE TABLE IF NOT EXISTS incident_analysis (
    incident_id VARCHAR(128) PRIMARY KEY,
    correlation_id VARCHAR(64) NOT NULL,
    application_name VARCHAR(128) NOT NULL,
    environment VARCHAR(16) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    result_json JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_incident_analysis_created_at
    ON incident_analysis (created_at DESC);
