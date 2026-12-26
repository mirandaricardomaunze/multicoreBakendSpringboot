-- Tabela de retenção na fonte do IRPS (art. 65-A do Código do IRPS, Lei n.º 11/2025), sobre o salário bruto mensal.
-- Os dependentes descem o imposto por um valor fixo, igual em todos os escalões (50 / 75 / 100 / 150 MT para
-- 1 / 2 / 3 / 4 ou mais): fica na configuração, não em cada escalão.
ALTER TABLE payroll_tax_configs ADD COLUMN IF NOT EXISTS dependent_reduction_1 NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE payroll_tax_configs ADD COLUMN IF NOT EXISTS dependent_reduction_2 NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE payroll_tax_configs ADD COLUMN IF NOT EXISTS dependent_reduction_3 NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE payroll_tax_configs ADD COLUMN IF NOT EXISTS dependent_reduction_4 NUMERIC(14,2) NOT NULL DEFAULT 0;

-- A configuração semeada automaticamente usava os escalões anuais divididos por 12 (30 000 MT davam 5 125 MT de
-- IRPS em vez de 1 362,50). Só ela é corrigida: reconhece-se pelo nome e pelos escalões de origem (3 500,01 a
-- 14 000); uma configuração criada ou alterada pela empresa fica como está. Os recibos já emitidos não mudam.
UPDATE payroll_tax_configs
SET name = 'MZ IRPS art. 65-A / INSS 3%/4%',
    legal_basis = 'Tabela de retenção na fonte do art. 65-A do Código do IRPS (Lei n.º 11/2025), sobre o salário bruto mensal; INSS 3% trabalhador e 4% empregador.',
    dependent_reduction_1 = 50, dependent_reduction_2 = 75, dependent_reduction_3 = 100, dependent_reduction_4 = 150
WHERE name LIKE 'MZ IRPS/INSS - Configura%Inicial'
  AND EXISTS (SELECT 1 FROM payroll_irps_brackets b WHERE b.config_id = payroll_tax_configs.id
              AND b.lower_bound = 3500.01 AND b.upper_bound = 14000 AND b.rate = 0.15 AND b.fixed_deduction = 175);

DELETE FROM payroll_irps_brackets
WHERE config_id IN (SELECT c.id FROM payroll_tax_configs c WHERE c.name = 'MZ IRPS art. 65-A / INSS 3%/4%')
  AND NOT EXISTS (SELECT 1 FROM payroll_irps_brackets n WHERE n.config_id = payroll_irps_brackets.config_id
                  AND n.lower_bound = 22250 AND n.rate = 0.15 AND n.fixed_deduction = 3137.50);

INSERT INTO payroll_irps_brackets (config_id, lower_bound, upper_bound, rate, fixed_deduction, dependent_deduction)
SELECT c.id, t.lower_bound, t.upper_bound, t.rate, t.fixed_deduction, 0
FROM payroll_tax_configs c
CROSS JOIN (VALUES
    (0.00,      20249.99,  0.0000, 0.00),
    (20250.00,  22249.99,  0.1000, 2025.00),
    (22250.00,  32749.99,  0.1500, 3137.50),
    (32750.00,  60749.99,  0.2000, 4775.00),
    (60750.00,  144749.99, 0.2500, 7812.50),
    (144750.00, NULL,      0.3200, 17945.00)
) AS t (lower_bound, upper_bound, rate, fixed_deduction)
WHERE c.name = 'MZ IRPS art. 65-A / INSS 3%/4%'
  AND NOT EXISTS (SELECT 1 FROM payroll_irps_brackets b WHERE b.config_id = c.id);
