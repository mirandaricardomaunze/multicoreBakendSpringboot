-- Menu modules each company shows or hides (docs/MODULOS_VISIVEIS_SPEC.md). One row per module once the company
-- chooses; no rows means it never chose, and nothing is hidden. Existing companies therefore keep their menu.
CREATE TABLE IF NOT EXISTS company_menu_modules (
    id          bigserial PRIMARY KEY,
    company_id  bigint       NOT NULL REFERENCES companies (id),
    module      varchar(40)  NOT NULL,
    visible     boolean      NOT NULL,
    created_at  timestamp(6) NOT NULL,
    updated_at  timestamp(6),
    created_by  varchar(255),
    CONSTRAINT uk_company_menu_module UNIQUE (company_id, module)
);
