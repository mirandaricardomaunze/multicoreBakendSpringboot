-- The approvals engine's limits per company (decision 2027-01-01); without a row the base limits apply (50 000 and
-- 250 000 MT). Only the administrator changes them.
CREATE TABLE IF NOT EXISTS approval_limits (
    id                 bigserial PRIMARY KEY,
    company_id         bigint         NOT NULL UNIQUE REFERENCES companies (id),
    auto_approve_limit numeric(19, 2) NOT NULL,
    manager_limit      numeric(19, 2) NOT NULL,
    updated_by         varchar(255),
    created_at         timestamp(6)   NOT NULL,
    updated_at         timestamp(6),
    created_by         varchar(255),
    CONSTRAINT approval_limits_order CHECK (auto_approve_limit >= 0 AND manager_limit >= auto_approve_limit)
);
