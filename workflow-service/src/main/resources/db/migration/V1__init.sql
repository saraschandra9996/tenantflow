CREATE TABLE IF NOT EXISTS work_items (
    id UUID PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    type VARCHAR(64) NOT NULL,
    priority VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    assignee_email VARCHAR(255),
    sla_due_at TIMESTAMPTZ,
    idempotency_key VARCHAR(255) UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_work_items_tenant_status ON work_items (tenant_id, status);
CREATE INDEX IF NOT EXISTS idx_work_items_tenant_assignee ON work_items (tenant_id, assignee_email);
CREATE INDEX IF NOT EXISTS idx_work_items_sla ON work_items (sla_due_at);
