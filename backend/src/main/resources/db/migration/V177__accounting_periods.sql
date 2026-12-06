-- Fecho mensal de período (docs/FECHO_PERIODO_SPEC.md, decisão do responsável de 2026-12-01).
create table if not exists accounting_periods (
    id            bigserial primary key,
    company_id    bigint       not null references companies (id),
    ref_year      integer      not null,
    ref_month     integer      not null,
    status        varchar(10)  not null default 'OPEN',
    closed_by     varchar(120),
    closed_at     timestamp,
    reopened_by   varchar(120),
    reopened_at   timestamp,
    reopen_reason varchar(500),
    created_at    timestamp    not null default current_timestamp,
    updated_at    timestamp,
    created_by    varchar(255),
    constraint uk_accounting_periods_company_month unique (company_id, ref_year, ref_month),
    constraint ck_accounting_periods_status check (status in ('OPEN', 'CLOSED'))
);
