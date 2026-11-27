CREATE TABLE IF NOT EXISTS tenant_usage (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    month VARCHAR(7) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    count BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_tenant_usage UNIQUE (tenant_id, month, event_type)
);

CREATE INDEX IF NOT EXISTS idx_tenant_usage_tenant_month ON tenant_usage (tenant_id, month);
