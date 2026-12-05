-- Automatic daily billing of recurring contracts, switched on per company (off by default), with the last run.
CREATE TABLE IF NOT EXISTS recurring_billing_settings (
    id                   bigserial PRIMARY KEY,
    company_id           bigint       NOT NULL UNIQUE REFERENCES companies (id),
    auto_billing_enabled boolean      NOT NULL DEFAULT false,
    last_run_at          timestamp(6),
    last_run_summary     varchar(500),
    created_at           timestamp(6) NOT NULL,
    updated_at           timestamp(6),
    created_by           varchar(255)
);
