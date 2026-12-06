-- Recepção no armazém da devolução na obra (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3, EN-07): quem recebeu e
-- quando; o stock volta com movimentos RETURN no armazém da guia.
ALTER TABLE site_returns ADD COLUMN IF NOT EXISTS received_at TIMESTAMP;
ALTER TABLE site_returns ADD COLUMN IF NOT EXISTS received_by VARCHAR(80);
