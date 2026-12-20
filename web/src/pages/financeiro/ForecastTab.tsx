/** Separador "Projecção Previsional" — CashFlowForecastPanel + DetailsPanel do desktop. */
import { useState } from 'react';
import {
  HiArrowPath, HiOutlineArrowDownCircle, HiOutlineArrowUpCircle, HiOutlineChartBar, HiOutlineDocumentArrowDown, HiOutlineWallet,
} from 'react-icons/hi2';
import { Button, Card, DataTable, ErrorState, KpiCard, KpiGrid, Loading, Tabs, type Column } from '@/components/ui';
import { openBlob } from '@/api/http';
import { useAction, useApi } from '@/hooks/api';
import { cashFlowForecastApi } from '@/api/modules/financeForecast';
import type { CashFlowBucketDTO, CashFlowItemDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney } from '@/lib/format';
import { cn } from '@/lib/cn';

const money = (v?: number | null, bold = false) => (
  <span className={cn((v ?? 0) < 0 && 'text-red-600', bold && 'font-semibold')}>{fmtMoney(v ?? 0)}</span>
);

export function ForecastTab() {
  const q = useApi(['finance', 'forecast'], cashFlowForecastApi.getForecast);
  const pdf = useAction(() => openBlob(cashFlowForecastApi.getForecastPdf()));
  const [detail, setDetail] = useState('receivables');

  const bucketCols: Column<CashFlowBucketDTO>[] = [
    { key: 'bucketLabel', header: 'Período Temporal' },
    { key: 'inflows', header: 'Entradas Previstas (+)', align: 'right', render: (b) => money(b.inflows) },
    { key: 'outflows', header: 'Saídas Previstas (-)', align: 'right', render: (b) => money(b.outflows) },
    { key: 'netMovement', header: 'Movimento Líquido', align: 'right', render: (b) => money(b.netMovement) },
    { key: 'projectedCumulativeBalance', header: 'Saldo Projectado Cumulativo', align: 'right', render: (b) => money(b.projectedCumulativeBalance, true) },
  ];
  const itemCols = (entity: string): Column<CashFlowItemDTO>[] => [
    { key: 'documentNumber', header: 'Documento' },
    { key: 'entityName', header: entity },
    { key: 'dueDate', header: 'Vencimento', render: (i) => fmtDate(i.dueDate) },
    { key: 'amount', header: 'Montante Pendente', align: 'right', render: (i) => fmtMoney(i.amount) },
    { key: 'bucketCode', header: 'Período' },
  ];

  const header = (
    <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
      <h2 className="text-base font-semibold">Previsão do Fluxo de Caixa</h2>
      <div className="flex gap-2">
        <Button variant="outline" icon={<HiArrowPath />} loading={q.isFetching} onClick={() => q.refetch()}>Actualizar</Button>
        <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} loading={pdf.isPending} onClick={() => pdf.mutate()}>Imprimir / PDF</Button>
      </div>
    </div>
  );
  if (q.isLoading) return <>{header}<Loading /></>;
  if (q.error || !q.data) return <>{header}<ErrorState error={q.error ?? 'Não foi possível carregar a projecção de tesouraria.'} onRetry={() => q.refetch()} /></>;
  const d = q.data;
  const st = d.alert?.status;
  const alertCls = st === 'CRITICAL' ? 'border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950/30 dark:text-red-300'
    : st === 'WARNING' ? 'border-amber-200 bg-amber-50 text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-300'
      : 'border-emerald-200 bg-emerald-50 text-emerald-800 dark:border-emerald-900 dark:bg-emerald-950/30 dark:text-emerald-300';
  const alertPrefix = st === 'CRITICAL' ? 'ALERTA CRÍTICO DE TESOURARIA' : st === 'WARNING' ? 'AVISO DE CAIXA' : 'SITUAÇÃO DE TESOURARIA ESTÁVEL';

  return (
    <>
      {header}
      <KpiGrid>
        <KpiCard label="Disponível Imediato" value={fmtMoney(d.totalAvailableLiquidity ?? 0)} icon={<HiOutlineWallet />} tone="blue" />
        <KpiCard label="Contas a Receber" value={fmtMoney(d.totalReceivables ?? 0)} icon={<HiOutlineArrowDownCircle />} tone="green" />
        <KpiCard label="Contas a Pagar" value={fmtMoney(d.totalPayables ?? 0)} icon={<HiOutlineArrowUpCircle />} tone="red" />
        <KpiCard label="Saldo Projectado Líquido" value={fmtMoney(d.netProjectedPosition ?? 0)} icon={<HiOutlineChartBar />} tone="slate" />
      </KpiGrid>
      {d.alert && (
        <div className={cn('mb-4 rounded-xl border px-4 py-3', alertCls)}>
          <div className="text-sm font-semibold">{alertPrefix}: {d.alert.alertMessage}</div>
          <div className="text-xs opacity-80">Recomendação: {d.alert.recommendation ?? 'Manter acompanhamento de rotina.'}</div>
        </div>
      )}
      <Card title="Matriz de Evolução Temporal da Liquidez (Horizontes Previsionais)" className="mb-4" bodyClassName="p-0">
        <DataTable columns={bucketCols} rows={d.buckets ?? []} search={false} rowKey={(b, i) => b.bucketCode ?? i} />
      </Card>
      <Tabs active={detail} onChange={setDetail} tabs={[
        { id: 'receivables', label: 'Maiores Recebimentos Previstos' }, { id: 'payables', label: 'Maiores Pagamentos a Fornecedores' },
      ]} />
      {detail === 'receivables'
        ? <DataTable columns={itemCols('Cliente')} rows={d.topReceivables ?? []} rowKey={(r, i) => `${r.id ?? ''}-${i}`} />
        : <DataTable columns={itemCols('Fornecedor')} rows={d.topPayables ?? []} rowKey={(r, i) => `${r.id ?? ''}-${i}`} />}
    </>
  );
}
