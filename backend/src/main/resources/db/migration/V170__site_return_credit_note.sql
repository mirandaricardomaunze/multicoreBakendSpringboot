-- Devolução na obra de guia já faturada (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3, EN-08): a recepção propõe uma
-- nota de crédito pendente que, aprovada, não volta a mexer no stock; a devolução guarda a nota ou o aviso.
ALTER TABLE credit_notes ADD COLUMN IF NOT EXISTS stock_already_returned BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE site_returns ADD COLUMN IF NOT EXISTS credit_note_id BIGINT;
ALTER TABLE site_returns ADD COLUMN IF NOT EXISTS credit_note_number VARCHAR(255);
ALTER TABLE site_returns ADD COLUMN IF NOT EXISTS credit_note_issue VARCHAR(500);
