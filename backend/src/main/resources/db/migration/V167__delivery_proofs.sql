-- Prova de entrega das guias de remessa (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2, EN-04): quem recebeu,
-- documento, assinatura e foto opcionais, quem registou e quando. Uma prova por guia, imutável.
CREATE TABLE IF NOT EXISTS delivery_proofs (
    id                BIGSERIAL PRIMARY KEY,
    guide_id          BIGINT       NOT NULL REFERENCES delivery_guides (id),
    receiver_name     VARCHAR(120) NOT NULL,
    receiver_document VARCHAR(40),
    signature         BYTEA,
    photo             BYTEA,
    delivered_at      TIMESTAMP    NOT NULL,
    delivered_by      VARCHAR(80),
    created_at        TIMESTAMP    NOT NULL,
    updated_at        TIMESTAMP,
    created_by        VARCHAR(255),
    CONSTRAINT uk_delivery_proofs_guide UNIQUE (guide_id)
);
