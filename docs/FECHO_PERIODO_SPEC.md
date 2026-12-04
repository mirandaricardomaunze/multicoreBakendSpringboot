# SPEC — Fecho mensal de período

Decisão do responsável em 2026-12-01, a partir da auditoria dos módulos. Até aqui nada impedia lançar, anular
faturas ou recibos, ou mexer em recibos de salário num mês já declarado ou exportado no SAF-T: o resumo de IVA,
o razão e a retenção declarada mudavam depois de entregues ao Estado.

## 1. Regra

- O **gestor** (MANAGER ou ADMIN) fecha um mês da empresa (`accounting_periods`, um registo por empresa, ano e mês).
- Com o mês fechado:
  - não se grava **lançamento contabilístico** com data desse mês (manual ou automático);
  - não se **anula fatura** emitida nesse mês: corrige-se com **nota de crédito** no mês aberto;
  - não se **anula recibo** com data desse mês.
- Só o **ADMIN** reabre, e reabrir **exige motivo**; fecho e reabertura ficam na auditoria
  (`ACCOUNTING_PERIOD_CLOSE`, `ACCOUNTING_PERIOD_REOPEN`).
- Um mês nunca fechado está aberto. Fechar um mês já fechado, ou reabrir um aberto, é recusado com mensagem.

## 2. Folha salarial

A folha já tem fecho próprio (`payroll_periods`, `PayrollPeriodService`), que só travava a emissão. Com a folha do
mês fechada passam também a ser recusados **aprovar, pagar e cancelar** recibos desse mês.

## 3. Harness

| ID    | Regra                                                                 | Teste                                  |
|-------|-----------------------------------------------------------------------|----------------------------------------|
| FP-01 | Fechar exige MANAGER/ADMIN; reabrir exige ADMIN e motivo; ambos auditados | `AccountingPeriodServiceTest`          |
| FP-02 | Lançamento com data num mês fechado é recusado                         | `AccountingPeriodServiceTest`          |
| FP-03 | Fatura emitida num mês fechado não se anula (nota de crédito)          | `ClosedPeriodCommercialTest`           |
| FP-04 | Recibo com data num mês fechado não se anula                           | `ClosedPeriodCommercialTest`           |
| FP-05 | Folha fechada recusa aprovar, pagar e cancelar recibos do mês          | `ClosedPayrollPeriodLifecycleTest`     |
| FP-06 | Desktop: Contabilidade › Períodos lista os meses, fecha e reabre       | `AccountingPeriodsPanelHarnessTest`    |
