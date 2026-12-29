-- A user can have one of the company's own roles (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4, PC-05).
--
-- Empty for everyone who has a base role, which stays in the role column: nobody's access changes with this script.
ALTER TABLE app_user_companies ADD COLUMN IF NOT EXISTS company_role_id BIGINT;

ALTER TABLE app_user_companies
    ADD CONSTRAINT fk_app_user_companies_company_role FOREIGN KEY (company_role_id) REFERENCES company_roles (id);

CREATE INDEX IF NOT EXISTS idx_app_user_companies_company_role ON app_user_companies (company_role_id);
