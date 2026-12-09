-- Devolução na obra das guias entregues (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3, EN-06): o que voltou por
-- linha da guia, motivo, quem registou e quando; nasce PENDING_RECEIPT e não mexe no stock.
CREATE TABLE IF NOT EXISTS site_returns (
    id             BIGSERIAL PRIMARY KEY,
    guide_id       BIGINT       NOT NULL REFERENCES delivery_guides (id),
    status         VARCHAR(20)  NOT NULL,
    reason         VARCHAR(255) NOT NULL,
    registered_at  TIMESTAMP    NOT NULL,
    registered_by  VARCHAR(80),
    cancel_reason  VARCHAR(255),
    cancelled_at   TIMESTAMP,
    cancelled_by   VARCHAR(80),
    created_at     TIMESTAMP    NOT NULL,
    updated_at     TIMESTAMP,
    created_by     VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS idx_site_returns_guide ON site_returns (guide_id, status);

CREATE TABLE IF NOT EXISTS site_return_lines (
    id             BIGSERIAL PRIMARY KEY,
    site_return_id BIGINT         NOT NULL REFERENCES site_returns (id),
    guide_line_id  BIGINT         NOT NULL REFERENCES delivery_guide_lines (id),
    quantity       NUMERIC(12, 3) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_site_return_lines_return ON site_return_lines (site_return_id);
