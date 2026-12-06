-- Dinheiro já devolvido em devoluções POS (numerário, cartão, transferência, móvel ou vale): o reembolso nunca passa
-- do que o cliente pagou além do que deve depois das notas. Auditoria 2026-12-01, prioridade média.
alter table invoices add column if not exists refunded_amount numeric(14,2) not null default 0;
