-- Recibo de salário cancelado deixa de ocupar o mês (decisão do responsável de 2026-12-01): pode emitir-se um novo
-- recibo para o mesmo colaborador e mês. Um índice parcial não existe em H2, por isso a unicidade passa a incluir
-- cancel_seq: 0 nos recibos válidos, o id do próprio recibo quando é cancelado.
alter table payslips add column if not exists cancel_seq bigint not null default 0;
update payslips set cancel_seq = id where status = 'CANCELLED';

alter table payslips drop constraint if exists payslips_employee_id_ref_year_ref_month_key;
alter table payslips drop constraint if exists uk_payslips_emp_year_month;
alter table payslips drop constraint if exists uk_payslips_emp_period_active;
alter table payslips add constraint uk_payslips_emp_period_active unique (employee_id, ref_year, ref_month, cancel_seq);
