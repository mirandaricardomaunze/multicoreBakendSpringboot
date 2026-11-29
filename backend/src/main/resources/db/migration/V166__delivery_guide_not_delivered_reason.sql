-- Motivo da entrega "Não entregue" (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1, EN-02); limpa-se ao reagendar.
ALTER TABLE delivery_guides ADD COLUMN IF NOT EXISTS not_delivered_reason VARCHAR(255);
