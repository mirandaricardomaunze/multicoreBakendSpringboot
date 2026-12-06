-- Talão de levantamento sem internet (docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md §3.3, LC2-05): o talão LV emitido
-- ao sincronizar um talão provisório guarda a data/hora real e quem o emitiu sem ligação (a chave fica em request_key).
ALTER TABLE material_pickups ADD COLUMN IF NOT EXISTS offline_issued_at TIMESTAMP;
ALTER TABLE material_pickups ADD COLUMN IF NOT EXISTS offline_issued_by VARCHAR(100);
