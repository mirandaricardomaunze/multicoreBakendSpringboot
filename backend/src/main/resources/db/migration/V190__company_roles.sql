-- Roles a company creates from a base role (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.3, PC-03).
--
-- The base roles live in the code and are never stored here. Each role keeps every permission key it has, not the
-- differences from its base role, so a permission added to the base role later is never granted silently.
CREATE TABLE IF NOT EXISTS company_roles (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT       NOT NULL REFERENCES companies (id),
    name        VARCHAR(60)  NOT NULL,
    base_role   VARCHAR(30)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP,
    created_by  VARCHAR(255),
    CONSTRAINT uk_company_roles_company_name UNIQUE (company_id, name),
    CONSTRAINT company_roles_base_role_check CHECK (base_role IN ('EMPLOYEE', 'SELLER', 'MANAGER', 'ADMIN'))
);

CREATE TABLE IF NOT EXISTS company_role_permissions (
    role_id         BIGINT      NOT NULL REFERENCES company_roles (id),
    permission_key  VARCHAR(80) NOT NULL,
    PRIMARY KEY (role_id, permission_key)
);
