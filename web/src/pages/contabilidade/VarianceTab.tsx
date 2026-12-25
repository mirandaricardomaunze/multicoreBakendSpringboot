/** Real vs Orçado — AccountingBudgetVarianceTab do desktop. */
import { useState } from 'react';
import { HiOutlineCalculator } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, EmptyState, ErrorState, Input, Select, type Column } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { accountingApi } from '@/api/modules/accounting';
import type { BudgetVarianceDirection, BudgetVarianceLineDTO } from '@/contracts/generated';
import { fmtMoney, fmtPercent } from '@/lib/format';
import { MONTHS, Summary, useIsManager } from './shared';

const DIR: Record<BudgetVarianceDirection, { label: string; tone: 'green' | 'red' | 'slate'; cls: string }> = {
  FAVORABLE: { label: 'Favorável', tone: 'green', cls: 'text-emerald-600' },
  UNFAVORABLE: { label: 'Desfavorável', tone: 'red', cls: 'text-red-600' },
  ON_BUDGET: { label: 'No orçamento', tone: 'slate', cls: '' },
};

export function VarianceTab() {
  const manager = useIsManager();
  const now = new Date();
  const [f, setF] = useState({ year: now.getFullYear(), month: now.getMonth() + 1, cumulative: false, center: '' });
  const [args, setArgs] = useState(f);
  const centers = useApi(['accounting', 'cost-centers'], accountingApi.listCostCenters, { enabled: manager });
  const q = useApi(['accounting', 'variance', args],
    () => accountingApi.getBudgetVariance(args.year, args.month, args.cumulative, args.center ? Number(args.center) : null), { enabled: manager });
  if (!manager) return <EmptyState title="Sem acesso" description="Só gestores e administradores consultam o real vs orçado." />;

  const cls = (l: BudgetVarianceLineDTO) => (l.direction ? DIR[l.direction].cls : '');
  const columns: Column<BudgetVarianceLineDTO>[] = [
    { key: 'account', header: 'Conta', value: (l) => `${l.accountCode} — ${l.accountName}` },
    { key: 'center', header: 'Centro', wideOnly: true, value: (l) => `${l.costCenterCode} — ${l.costCenterName}` },
    { key: 'budgeted', header: 'Orçado', align: 'right', render: (l) => fmtMoney(l.budgeted) },
    { key: 'actual', header: 'Real', align: 'right', render: (l) => fmtMoney(l.actual) },
    { key: 'variance', header: 'Desvio', align: 'right', render: (l) => <span className={cls(l)}>{fmtMoney(l.variance)}</span> },
    { key: 'variancePercent', header: 'Desvio %', align: 'right', render: (l) => <span className={cls(l)}>{fmtPercent(l.variancePercent, 2)}</span> },
    { key: 'direction', header: 'Situação', value: (l) => (l.direction ? DIR[l.direction].label : ''),
      render: (l) => (l.direction ? <Badge tone={DIR[l.direction].tone}>{DIR[l.direction].label}</Badge> : null) },
  ];
  const r = q.data;
  const lines = r?.lines ?? [];
  const unfav = lines.filter((l) => l.direction === 'UNFAVORABLE').length;
  const when = r ? (r.cumulative ? `Janeiro a ${MONTHS[r.month - 1]}` : MONTHS[r.month - 1]) : '';
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <Input label="Ano" type="number" value={f.year} onChange={(e) => setF({ ...f, year: Number(e.target.value) })} containerClassName="w-24" />
        <Select label="Mês" value={f.month} onChange={(e) => setF({ ...f, month: Number(e.target.value) })} containerClassName="w-36"
          options={MONTHS.map((m, i) => ({ value: i + 1, label: m }))} />
        <Select label="Período" value={f.cumulative ? 'C' : 'M'} onChange={(e) => setF({ ...f, cumulative: e.target.value === 'C' })} containerClassName="w-56"
          options={[{ value: 'M', label: 'Só o mês' }, { value: 'C', label: 'Acumulado (Jan até ao mês)' }]} />
        <Select label="Centro" value={f.center} onChange={(e) => setF({ ...f, center: e.target.value })} containerClassName="w-56"
          options={[{ value: '', label: 'Todos os centros' }, ...(centers.data ?? []).map((c) => ({ value: String(c.id), label: `${c.code} — ${c.name}` }))]} />
        <Button icon={<HiOutlineCalculator />} loading={q.isFetching}
          onClick={() => (JSON.stringify(f) === JSON.stringify(args) ? q.refetch() : setArgs(f))}>Calcular</Button>
      </Card>
      {q.error ? <ErrorState error={q.error} onRetry={() => q.refetch()} /> : (
        <>
          <DataTable columns={columns} rows={lines} loading={q.isLoading} rowKey={(l, i) => `${l.accountCode}-${l.costCenterId}-${i}`} />
          {r && (
            <Summary>
              {lines.length === 0
                ? <><b>{when} de {r.year}:</b> sem orçamento nem real no período.</>
                : <><b>{when} de {r.year}</b> · {lines.length} {lines.length === 1 ? 'linha' : 'linhas'} · {unfav} {unfav === 1 ? 'desfavorável' : 'desfavoráveis'}</>}
            </Summary>
          )}
        </>
      )}
    </>
  );
}
