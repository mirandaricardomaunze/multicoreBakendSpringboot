-- Excess IRPS withheld with the old configuration (annual brackets divided by 12), returned to the employee on the
-- next payslip once the accountant approves it. See docs/HR_PAYROLL_SPEC.md, "Regularização do IRPS retido a mais".
ALTER TABLE payslips ADD COLUMN IF NOT EXISTS irps_refund NUMERIC(14, 2) NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS irps_refunds (
    id                  BIGSERIAL PRIMARY KEY,
    company_id          BIGINT         NOT NULL REFERENCES companies (id),
    employee_id         BIGINT         NOT NULL REFERENCES employees (id),
    origin_payslip_id   BIGINT         NOT NULL REFERENCES payslips (id),
    withheld            NUMERIC(14, 2) NOT NULL,
    due                 NUMERIC(14, 2) NOT NULL,
    amount              NUMERIC(14, 2) NOT NULL,
    dependents          INTEGER        NOT NULL,
    approved_by         VARCHAR(255)   NOT NULL,
    approved_at         TIMESTAMP      NOT NULL,
    applied_payslip_id  BIGINT         REFERENCES payslips (id),
    created_at          TIMESTAMP      NOT NULL,
    updated_at          TIMESTAMP,
    created_by          VARCHAR(255),
    CONSTRAINT uk_irps_refunds_origin UNIQUE (origin_payslip_id)
);

CREATE INDEX IF NOT EXISTS idx_irps_refunds_employee ON irps_refunds (employee_id);
CREATE INDEX IF NOT EXISTS idx_irps_refunds_applied ON irps_refunds (applied_payslip_id);
