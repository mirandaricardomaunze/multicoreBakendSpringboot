/**
 * Talho — equivalente web do módulo "Talho" do desktop (gui/sector/ButcheryPanel.java):
 * separador "Desmanchas" (últimos 90 dias, detalhe dos cortes com custo/kg, rendimento e margem) e
 * separador "Modelos de Desmancha".
 */
import { useMemo, useState } from 'react';
import { HiOutlineArrowPath, HiOutlineNoSymbol, HiOutlinePencil, HiOutlinePlus, HiOutlineScissors, HiOutlineScale, HiOutlineExclamationTriangle, HiOutlineChartPie, HiOutlineSquares2X2 } from 'react-icons/hi2';
import {
  Badge, Button, Card, DataTable, EmptyState, KpiCard, KpiGrid, PageHeader, ReasonDialog, Tabs, useTab, type Column, useRevealDetail,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { sectorButcheryApi } from '@/api/modules/sectorButchery';
import type { BreakdownTemplateDTO, CarcassBreakdownDTO, CarcassBreakdownLineDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { datePart, monthStart, sum } from '@/components/sector/shared';
import { BreakdownForm } from './BreakdownForm';
import { TemplateForm } from './TemplateForm';

export const pct = (v: number | null | undefined) => (v == null ? '—' : `${Number(v).toFixed(1).replace('.', ',')}%`);
const kg = (v: number | null | undefined) => fmtNumber(v ?? 0);

function margin(l: CarcassBreakdownLineDTO): string {
  const price = Number(l.unitSalePrice ?? 0);
  if (!price) return '—';
  return pct(((price - Number(l.costPerKg ?? 0)) * 100) / price);
}

export default function TalhoPage() {
  const [tab, setTab] = useTab('breakdowns');
  // A seller only reads breakdowns and templates (SellerWritePolicy) and never sees their cost or margin.
  const canChange = useCanChangeRecords();
  const breakdowns = useApi(['sector', 'butchery', 'breakdowns'], () => sectorButcheryApi.breakdowns(90));
  const templates = useApi(['sector', 'butchery', 'templates'], sectorButcheryApi.templates);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const detailGrid = useRevealDetail(selectedId);
  const [newOpen, setNewOpen] = useState(false);
  const [template, setTemplate] = useState<BreakdownTemplateDTO | null | undefined>(undefined);
  const [cancelling, setCancelling] = useState<CarcassBreakdownDTO | null>(null);
  const [warning, setWarning] = useState<string | null>(null);

  const all = useMemo(() => breakdowns.data ?? [], [breakdowns.data]);
  const selected = all.find((b) => b.id === selectedId) ?? null;

  const kpi = useMemo(() => {
    const start = monthStart();
    const month = all.filter((b) => b.status === 'POSTED' && b.createdAt && datePart(b.createdAt) >= start);
    const input = sum(month, (b) => b.inputKg);
    const loss = sum(month, (b) => b.lossKg);
    return {
      count: month.length, input, loss: input === 0 ? '—' : pct((loss * 100) / input),
      above: month.filter((b) => b.lossAboveTolerance).length,
    };
  }, [all]);

  const cancel = useAction((p: { id: number; reason: string }) => sectorButcheryApi.cancel(p.id, p.reason), {
    success: (r) => `Desmancha ${r.number} anulada: carcaça reposta.`,
    invalidate: [['sector', 'butchery']], onSuccess: () => setCancelling(null),
  });

  const refresh = () => { breakdowns.refetch(); templates.refetch(); };

  const columns: Column<CarcassBreakdownDTO>[] = [
    { key: 'createdAt', header: 'Data', render: (b) => fmtDate(datePart(b.createdAt)) },
    { key: 'number', header: 'Nº' },
    { key: 'sourceProductName', header: 'Carcaça' },
    { key: 'inputKg', header: 'Entrada (kg)', align: 'right', render: (b) => kg(b.inputKg) },
    { key: 'outputKg', header: 'Cortes (kg)', align: 'right', render: (b) => kg(b.outputKg) },
    {
      key: 'lossPct', header: 'Perda', align: 'right',
      render: (b) => <span className={b.lossAboveTolerance ? 'font-semibold text-red-600' : ''}>{pct(b.lossPct)}{b.lossAboveTolerance ? ' acima' : ''}</span>,
    },
    ...(canChange ? [{ key: 'inputCost', header: 'Custo', align: 'right', render: (b) => fmtMoney(b.inputCost) } as Column<CarcassBreakdownDTO>] : []),
    { key: 'status', header: 'Estado', render: (b) => <Badge tone={b.status === 'CANCELLED' ? 'red' : 'green'}>{b.status === 'CANCELLED' ? 'Anulada' : 'Registada'}</Badge> },
  ];

  const cutColumns: Column<CarcassBreakdownLineDTO>[] = [
    { key: 'productName', header: 'Corte' },
    { key: 'kg', header: 'Peso (kg)', align: 'right', render: (l) => kg(l.kg) },
    { key: 'realYieldPct', header: 'Rend. real', align: 'right', render: (l) => pct(l.realYieldPct) },
    { key: 'expectedYieldPct', header: 'Rend. esperado', align: 'right', render: (l) => pct(l.expectedYieldPct) },
    ...(canChange ? [{ key: 'costPerKg', header: 'Custo/kg', align: 'right', render: (l) => fmtMoney(l.costPerKg) } as Column<CarcassBreakdownLineDTO>] : []),
    { key: 'unitSalePrice', header: 'Preço/kg', align: 'right', render: (l) => fmtMoney(l.unitSalePrice) },
    ...(canChange ? [{ key: 'margin', header: 'Margem', align: 'right', render: margin, value: (l) => margin(l) } as Column<CarcassBreakdownLineDTO>] : []),
  ];

  const templateColumns: Column<BreakdownTemplateDTO>[] = [
    { key: 'name', header: 'Modelo' },
    { key: 'sourceProductName', header: 'Carcaça' },
    { key: 'lines', header: 'Cortes', align: 'right', render: (t) => t.lines?.length ?? 0, value: (t) => t.lines?.length ?? 0 },
    { key: 'expectedYieldTotal', header: 'Rend. esperado', align: 'right', render: (t) => pct(t.expectedYieldTotal) },
    { key: 'lossTolerancePct', header: 'Perda aceite', align: 'right', render: (t) => pct(t.lossTolerancePct) },
    { key: 'active', header: 'Estado', render: (t) => <Badge tone={t.active ? 'green' : 'slate'}>{t.active ? 'Activo' : 'Inactivo'}</Badge> },
    ...(canChange ? [{ key: 'actions', header: '', align: 'right', sortable: false, render: (t) => <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setTemplate(t)}>Editar</Button> } as Column<BreakdownTemplateDTO>] : []),
  ];

  const avgCost = Number(selected?.costPerSaleableKg ?? 0);

  return (
    <>
      <PageHeader title="Talho" subtitle="Desmancha de carcaças: cortes por peso, custo real de cada kg, rendimento contra o modelo e perda." icon={<HiOutlineScissors />}
        actions={<Button variant="outline" icon={<HiOutlineArrowPath />} onClick={refresh}>Actualizar</Button>} />
      <KpiGrid>
        <KpiCard label="Desmanchas no mês" value={kpi.count} hint="Carcaças cortadas" tone="blue" icon={<HiOutlineScissors />} />
        <KpiCard label="Kg processados" value={`${fmtNumber(kpi.input)} kg`} hint="Entrada no mês" tone="slate" icon={<HiOutlineScale />} />
        <KpiCard label="Perda média" value={kpi.loss} hint="Peso não aproveitado" tone="amber" icon={<HiOutlineChartPie />} />
        <KpiCard label="Acima do aceite" value={kpi.above} hint="Rever pesagens" tone="red" icon={<HiOutlineExclamationTriangle />} />
      </KpiGrid>

      {warning && (
        <div className="mb-4 flex items-start justify-between gap-3 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800 dark:border-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
          <span><b>Perda acima do aceite.</b> {warning}</span>
          <Button size="xs" variant="ghost" onClick={() => setWarning(null)}>Fechar</Button>
        </div>
      )}

      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'breakdowns', label: 'Desmanchas', icon: <HiOutlineScissors /> },
        { id: 'templates', label: 'Modelos de Desmancha', icon: <HiOutlineSquares2X2 /> },
      ]} />

      {tab === 'breakdowns' ? (
        <div ref={detailGrid} className="grid gap-4 xl:grid-cols-[11fr_9fr]">
          <div>
            <h3 className="mb-2 text-sm font-semibold text-slate-700 dark:text-slate-200">Desmanchas (últimos 90 dias)</h3>
            <DataTable columns={columns} rows={all} loading={breakdowns.isLoading} searchPlaceholder="Carcaça ou número…"
              onRowClick={(b) => setSelectedId(b.id ?? null)} selectedKey={selectedId}
              toolbar={canChange ? <>
                <Button size="sm" variant="outline" icon={<HiOutlineNoSymbol />} disabled={selected?.status !== 'POSTED'}
                  title="Repõe a carcaça e retira os cortes (só gestão; recusa se já houve venda)" onClick={() => selected && setCancelling(selected)}>Anular</Button>
                <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setNewOpen(true)}>Nova Desmancha</Button>
              </> : <span className="text-xs text-muted">Consulta: o seu perfil não altera dados neste módulo.</span>} />
          </div>
          {selected ? (
            <Card title={`${selected.number} · ${selected.sourceProductName ?? ''}`}>
              <p className="mb-3 text-xs text-muted">
                {selected.templateName ? `Modelo ${selected.templateName}` : 'Sem modelo'} · {selected.warehouseName}
                {selected.reference ? ` · ${selected.reference}` : ''} · por {selected.createdBy}
                {selected.cancellationReason ? ` · Anulada: ${selected.cancellationReason}` : ''}
              </p>
              <DataTable columns={cutColumns} rows={selected.lines ?? []} search={false} dense rowKey={(l, i) => `${l.productId}-${i}`} />
              <p className={`mt-3 text-sm font-semibold ${selected.lossAboveTolerance ? 'text-red-600' : 'text-emerald-600'}`}>
                Entrada {kg(selected.inputKg)} kg · Cortes {kg(selected.outputKg)} kg · Perda {kg(selected.lossKg)} kg ({pct(selected.lossPct)}
                {selected.lossTolerancePct != null ? `, aceite ${pct(selected.lossTolerancePct)}` : ''}){canChange ? ` · Custo médio ${fmtMoney(avgCost)}/kg vendável` : ''}
              </p>
            </Card>
          ) : (
            <Card>
              <EmptyState title={canChange ? 'Quanto custa cada kg' : 'Cortes de cada desmancha'}
                description={canChange
                  ? 'Escolha uma desmancha para ver os cortes, o custo por kg de cada um, o rendimento comparado com o modelo e a margem ao preço de venda actual.'
                  : 'Escolha uma desmancha para ver os cortes e o rendimento comparado com o modelo.'} />
            </Card>
          )}
        </div>
      ) : (
        <>
          <p className="mb-2 text-sm text-muted">Cada modelo diz que cortes uma carcaça deve dar e quanto se aceita perder.</p>
          <DataTable columns={templateColumns} rows={templates.data} loading={templates.isLoading} searchPlaceholder="Pesquisar modelos…"
            toolbar={canChange ? <Button size="sm" variant="success" icon={<HiOutlinePlus />} onClick={() => setTemplate(null)}>Novo Modelo</Button> : undefined} />
        </>
      )}

      {newOpen && (
        <BreakdownForm templates={templates.data ?? []} onClose={() => setNewOpen(false)}
          onPosted={(p) => {
            setNewOpen(false);
            setSelectedId(p.id ?? null);
            if (p.lossAboveTolerance) {
              setWarning(`A desmancha ${p.number} perdeu ${pct(p.lossPct)} (aceite ${pct(p.lossTolerancePct)}). Confirme pesagens e cortes.`);
            }
          }} />
      )}
      {template !== undefined && <TemplateForm existing={template} onClose={() => setTemplate(undefined)} />}

      <ReasonDialog open={!!cancelling} onClose={() => setCancelling(null)} loading={cancel.isPending}
        title={`Anular Desmancha ${cancelling?.number ?? ''}`} label="Motivo da anulação (fica na auditoria)" confirmLabel="Anular"
        onConfirm={(reason) => cancelling?.id && cancel.mutate({ id: cancelling.id, reason })} />
    </>
  );
}
