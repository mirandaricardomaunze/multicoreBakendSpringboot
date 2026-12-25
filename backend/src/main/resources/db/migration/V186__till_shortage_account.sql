-- Conta das faltas de caixa (decisão de 2026-12-25): no fecho, uma falta debita 6801 e credita 1101 Caixa geral;
-- uma sobra debita 1101 e credita 7501 Outros proveitos operacionais (que já existe).
--
-- As empresas novas recebem-nas do plano semeado (PgcNirfChart). Aqui só as empresas que JÁ têm plano:
-- acrescenta-se cada conta em falta, sem tocar nas que existem (mesmo código = mantém-se a do contabilista).
-- Repetível: o NOT EXISTS impede duplicados.
INSERT INTO accounts (code, name, company_id, account_class, nature, postable, active, parent_code,
                      created_at, created_by)
SELECT s.code, s.name, c.id, s.account_class, s.nature, s.postable, TRUE, s.parent_code,
       CURRENT_TIMESTAMP, 'flyway'
FROM companies c
CROSS JOIN (VALUES
    ('68',   'Outros custos operacionais', 'CUSTOS_E_PERDAS', 'DEVEDORA', FALSE, '6'),
    ('6801', 'Faltas de caixa',            'CUSTOS_E_PERDAS', 'DEVEDORA', TRUE,  '680')
) AS s (code, name, account_class, nature, postable, parent_code)
WHERE EXISTS (SELECT 1 FROM accounts a WHERE a.company_id = c.id)
  AND NOT EXISTS (SELECT 1 FROM accounts a WHERE a.company_id = c.id AND a.code = s.code);
