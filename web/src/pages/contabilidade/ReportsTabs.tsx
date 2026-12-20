/** Balancete, Razão, Demonstrações e Resultados por centro — separadores de leitura da contabilidade do desktop. */
import { useState } from 'react';
import { HiOutlineArchiveBox, HiOutlineCalculator, HiOutlineDocumentArrowDown, HiOutlineMagnifyingGlass } from 'react-icons/hi2';
import { Button, Card, DataTable, ErrorState, Input, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { CostCenterResultLineDTO, FinancialStatementLineDTO, LedgerMovementDTO, TrialBalanceLineDTO } from '@/contracts/generated';
import { firstDayOfMonth, fmtDate, fmtMoney, today } from '@/lib/format';
import { DateRange, Summary } from './shared';

const m = (v?: number | null) => fmtMoney(v ?? 0);

/* ───────── Balancete ───────── */
export function TrialBalanceTab() {
  const [from, setFrom] = useState(firstDayOfMonth());
  const [to, setTo] = useState(today());
  const [args, setArgs] = useState({ from, to });
  const q = useApi(['accounting', 'trial-balance', args.from, args.to], () => accountingApi.getTrialBalance(args.from, args.to));
  const [adjustMsg, setAdjustMsg] = useState<string | null>(null);
  const adjust = useAction(accountingApi.adjustInventory, {
    success: (r) => (r.posted ? 'Existências acertadas ao stock físico' : 'Existências já coincidiam com o stock'),
    invalidate: [['accounting']],
    onSuccess: (r) => setAdjustMsg(`Mercadorias: stock ${m(r.goodsStockValue)}, contabilidade ${m(r.goodsBookValue)}. `
      + `Produtos acabados: stock ${m(r.finishedStockValue)}, contabilidade ${m(r.finishedBookValue)}.`),
  });
  const columns: Column<TrialBalanceLineDTO>[] = [
    { key: 'accountCode', header: 'Conta' },
    { key: 'accountName', header: 'Nome' },
    { key: 'classLabel', header: 'Classe' },
    { key: 'totalDebit', header: 'Débito', align: 'right', render: (l) => m(l.totalDebit) },
    { key: 'totalCredit', header: 'Crédito', align: 'right', render: (l) => m(l.totalCredit) },
    { key: 'balance', header: 'Saldo', align: 'right', render: (l) => <b>{m(l.balance)}</b> },
  ];
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <DateRange from={from} to={to} onFrom={setFrom} onTo={setTo} />
        <Button icon={<HiOutlineCalculator />} loading={q.isFetching} onClick={() => (args.from === from && args.to === to ? q.refetch() : setArgs({ from, to }))}>Calcular</Button>
        <Button variant="outline" icon={<HiOutlineArchiveBox />} loading={adjust.isPending} onClick={() => adjust.mutate()}
          title="Acerta Mercadorias (3201) e Produtos acabados (3401) ao stock físico ao custo.">Acertar existências</Button>
      </Card>
      {adjustMsg && <Summary>{adjustMsg}</Summary>}
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={q.data?.lines} loading={q.isLoading} pageSize={100} rowKey={(l) => l.accountCode ?? ''} />
          {q.data && (
            <Summary>
              <b>Total débito:</b> {m(q.data.totalDebit)} · <b>Total crédito:</b> {m(q.data.totalCredit)} ·{' '}
              {q.data.balanced ? <b className="text-emerald-600">Balancete fecha</b> : <b className="text-red-600">NÃO FECHA — há lançamentos corrompidos</b>}
            </Summary>
          )}
        </>
      )}
    </>
  );
}

/* ───────── Razão ───────── */
export function LedgerTab() {
  const [code, setCode] = useState('2101');
  const [from, setFrom] = useState(firstDayOfMonth());
  const [to, setTo] = useState(today());
  const [args, setArgs] = useState({ code: '2101', from, to });
  const q = useApi(['accounting', 'ledger', args.code, args.from, args.to], () => accountingApi.getLedger(args.code, args.from, args.to), { enabled: !!args.code });
  const columns: Column<LedgerMovementDTO>[] = [
    { key: 'date', header: 'Data', render: (l) => fmtDate(l.date) },
    { key: 'entryNumber', header: 'Lançamento' },
    { key: 'description', header: 'Descrição' },
    { key: 'sourceDocumentNumber', header: 'Documento' },
    { key: 'debit', header: 'Débito', align: 'right', render: (l) => m(l.debit) },
    { key: 'credit', header: 'Crédito', align: 'right', render: (l) => m(l.credit) },
    { key: 'runningBalance', header: 'Saldo', align: 'right', render: (l) => <b>{m(l.runningBalance)}</b> },
  ];
  const d = q.data;
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <Input label="Conta" value={code} onChange={(e) => setCode(e.target.value)} containerClassName="w-32" />
        <DateRange from={from} to={to} onFrom={setFrom} onTo={setTo} />
        <Button icon={<HiOutlineMagnifyingGlass />} loading={q.isFetching} onClick={() => setArgs({ code: code.trim(), from, to })}>Ver Extracto</Button>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={d?.movements} loading={q.isLoading} search={false} pageSize={100} rowKey={(_, i) => i} />
          {d && (
            <Summary>
              <div className="font-semibold">{d.accountCode} — {d.accountName}</div>
              Saldo de abertura: {m(d.openingBalance)} · Débitos: {m(d.totalDebit)} · Créditos: {m(d.totalCredit)} · <b>Saldo final: {m(d.closingBalance)}</b>
            </Summary>
          )}
        </>
      )}
    </>
  );
}

/* ───────── Demonstrações ───────── */
interface StatementRow extends FinancialStatementLineDTO { section: string }
export function StatementsTab() {
  const [from, setFrom] = useState(`${today().slice(0, 4)}-01-01`);
  const [to, setTo] = useState(today());
  const [args, setArgs] = useState({ from, to });
  const q = useApi(['accounting', 'statements', args.from, args.to], async () => {
    const [income, balance] = await Promise.all([accountingApi.getIncomeStatement(args.from, args.to), accountingApi.getBalanceSheet(args.to)]);
    return { income, balance };
  });
  const columns: Column<StatementRow>[] = [
    { key: 'section', header: 'Secção' },
    { key: 'accountCode', header: 'Conta' },
    { key: 'accountName', header: 'Nome' },
    { key: 'amount', header: 'Valor', align: 'right', render: (l) => m(l.amount) },
  ];
  const tag = (section: string, lines?: FinancialStatementLineDTO[] | null) => (lines ?? []).map((l) => ({ ...l, section }));
  const d = q.data;
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <DateRange from={from} to={to} onFrom={setFrom} onTo={setTo} />
        <Button icon={<HiOutlineCalculator />} loading={q.isFetching} onClick={() => (args.from === from && args.to === to ? q.refetch() : setArgs({ from, to }))}>Calcular</Button>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <Card title="Demonstração de resultados" className="mb-4" bodyClassName="p-0">
            <DataTable columns={columns} rows={d ? [...tag('Proveitos', d.income.revenues), ...tag('Custos', d.income.expenses)] : []}
              loading={q.isLoading} search={false} pageSize={100} rowKey={(l, i) => `${l.section}-${l.accountCode}-${i}`} />
          </Card>
          <Card title="Balanço" bodyClassName="p-0">
            <DataTable columns={columns} rows={d ? [...tag('Activo', d.balance.assets), ...tag('Passivo', d.balance.liabilities), ...tag('Capital', d.balance.equity)] : []}
              loading={q.isLoading} search={false} pageSize={100} rowKey={(l, i) => `${l.section}-${l.accountCode}-${i}`} />
          </Card>
          {d && (
            <Summary>
              <b>Resultado:</b> {m(d.income.netResult)} · <b>Activo:</b> {m(d.balance.totalAssets)} · <b>Capital + Passivo:</b> {m(d.balance.totalEquityAndLiabilities)} ·{' '}
              {d.balance.balanced ? <b className="text-emerald-600">Balanço fecha</b> : <b className="text-red-600">NÃO FECHA</b>}
            </Summary>
          )}
        </>
      )}
    </>
  );
}

/* ───────── Resultados por centro ───────── */
export function CostCenterResultTab() {
  const [from, setFrom] = useState(firstDayOfMonth());
  const [to, setTo] = useState(today());
  const [args, setArgs] = useState({ from, to });
  const q = useApi(['accounting', 'cost-center-result', args.from, args.to], () => accountingApi.getCostCenterResult(args.from, args.to));
  const d = q.data;
  const rows: CostCenterResultLineDTO[] = d
    ? [...(d.centers ?? []), { costCenterId: -1, costCenterCode: '', costCenterName: 'Total', revenue: d.totalRevenue, expense: d.totalExpense, result: d.netResult }]
    : [];
  const columns: Column<CostCenterResultLineDTO>[] = [
    { key: 'costCenterCode', header: 'Código', sortable: false, render: (l) => (l.costCenterId == null ? '' : l.costCenterCode) },
    { key: 'costCenterName', header: 'Centro de custo', sortable: false,
      render: (l) => (l.costCenterId === -1 ? <b>Total</b> : l.costCenterId == null ? 'Sem centro' : l.costCenterName) },
    { key: 'revenue', header: 'Proveitos', align: 'right', sortable: false, render: (l) => m(l.revenue) },
    { key: 'expense', header: 'Custos', align: 'right', sortable: false, render: (l) => m(l.expense) },
    { key: 'result', header: 'Resultado', align: 'right', sortable: false, render: (l) => <b>{m(l.result)}</b> },
  ];
  const exportCsv = () => {
    const esc = (v: unknown) => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const lines = [['Código', 'Centro de custo', 'Proveitos', 'Custos', 'Resultado'].map(esc).join(';'),
      ...rows.map((l) => [l.costCenterId === -1 || l.costCenterId == null ? '' : l.costCenterCode,
        l.costCenterId === -1 ? 'Total' : l.costCenterId == null ? 'Sem centro' : l.costCenterName,
        l.revenue ?? 0, l.expense ?? 0, l.result ?? 0].map(esc).join(';'))];
    const url = URL.createObjectURL(new Blob(['﻿' + lines.join('\n')], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url; a.download = 'resultados-por-centro.csv'; a.click();
    setTimeout(() => URL.revokeObjectURL(url), 10_000);
  };
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <DateRange from={from} to={to} onFrom={setFrom} onTo={setTo} />
        <Button icon={<HiOutlineCalculator />} loading={q.isFetching} onClick={() => (args.from === from && args.to === to ? q.refetch() : setArgs({ from, to }))}>Calcular</Button>
        <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} disabled={!d} onClick={exportCsv}>Exportar CSV</Button>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={rows} loading={q.isLoading} search={false} pageSize={100} rowKey={(l, i) => `${l.costCenterId ?? 'none'}-${i}`} />
          {d && <Summary><b>Período:</b> {fmtDate(d.from)} a {fmtDate(d.to)} · <b>Resultado:</b> {m(d.netResult)}</Summary>}
        </>
      )}
    </>
  );
}
