/**
 * Plano de Produção — equivalente a gui/sector/ProductionPlanPanel.java (SectorModules.addProductionPlan).
 * Abre o dia, sugere pelas vendas, ajusta quantidades, mostra a matéria-prima em falta, aponta lotes e fecha o dia
 * com as sobras. As receitas são as fichas técnicas (BOM) normais da produção.
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import {
  HiArrowPath, HiChevronLeft, HiChevronRight, HiOutlineBanknotes, HiOutlineCheckCircle, HiOutlineClipboardDocumentList, HiOutlineClock,
  HiOutlineFire, HiOutlineLightBulb, HiOutlineLockClosed, HiOutlinePlus, HiOutlineBookOpen, HiOutlineTruck,
} from 'react-icons/hi2';
import {
  Badge, Button, Card, Checkbox, DataTable, ErrorState, Input, KpiCard, KpiGrid, Loading, Modal, PageHeader, Select, Tabs, useTab, type Column, ActionMenu, FilterBar,
} from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useCanChangeRecords } from '@/hooks/useAccess';
import { sectorProductionPlanApi } from '@/api/modules/sectorProductionPlan';
import { companyId, requestKey, sectorLookups } from '@/api/modules/sectorLookups';
import type { BillOfMaterialsDTO, MaterialRequirementDTO, ProductionPlanDTO, ProductionPlanLineDTO, ProductionRunDTO } from '@/contracts/generated';
import { fmtDate, fmtInt, fmtMoney, fmtNumber, today } from '@/lib/format';
import { parseNum, sum, useSalesWarehouses } from '@/components/sector/shared';

const KEY = ['sector', 'production-plan'];

function shift(d: string, n: number): string {
  const x = new Date(`${d}T00:00:00`);
  x.setDate(x.getDate() + n);
  return `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, '0')}-${String(x.getDate()).padStart(2, '0')}`;
}
const qty = (v: number | null | undefined) => (v == null ? '—' : fmtNumber(v));

interface Row { bomId: number; productName: string; bomName: string; planned: string }

export default function PlanoProducaoPage() {
  const [tab, setTab] = useTab('plan');
  // A seller only reads the plan (SellerWritePolicy) and never sees production cost.
  const canChange = useCanChangeRecords();
  const [date, setDate] = useState(today());
  const warehouses = useSalesWarehouses();
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  useEffect(() => {
    if (warehouseId == null && warehouses.data?.length) setWarehouseId(warehouses.data[0].id ?? null);
  }, [warehouses.data, warehouseId]);

  const plan = useApi([...KEY, 'day', warehouseId, date], () => sectorProductionPlanApi.day(warehouseId!, date), { enabled: warehouseId != null });
  const planId = plan.data?.id ?? null;
  const needs = useApi([...KEY, 'needs', planId], () => sectorProductionPlanApi.requirements(planId!), { enabled: planId != null });
  // Sellers read the recipes (BOMs) to build the plan (ApiRolePolicy, PLANO_PRODUCAO_SPEC); changing them is management.
  const boms = useApi([...KEY, 'boms'], sectorLookups.listBoms);
  const recipes = useMemo(() => (boms.data ?? []).filter((b) => b.active && (!b.bomType || b.bomType === 'STANDARD')), [boms.data]);

  const p = plan.data;
  const lines = p?.lines ?? [];
  const closed = p?.status === 'CLOSED';
  const open = !closed;
  const busy = plan.isLoading || warehouses.isLoading;
  const warehouseName = warehouses.data?.find((w) => w.id === warehouseId)?.name ?? '';

  return (
    <>
      <PageHeader title="Plano de Produção" icon={<HiOutlineClipboardDocumentList />}
        subtitle="Plano do dia pelas vendas, matéria-prima em falta, lotes tirados do forno com custo real e fecho com sobras." />
      <KpiGrid>
        <KpiCard label="Receitas no plano" hint="Produtos a fazer hoje" tone="blue" icon={<HiOutlineClipboardDocumentList />} value={busy ? '…' : fmtInt(lines.length)} />
        <KpiCard label="Produzido" hint="Unidades tiradas do forno" tone="green" icon={<HiOutlineCheckCircle />} value={busy ? '…' : fmtNumber(sum(lines, (l) => l.producedQty))} />
        <KpiCard label="Por produzir" hint="Ainda falta fazer" tone="amber" icon={<HiOutlineClock />} value={busy ? '…' : fmtNumber(sum(lines, (l) => l.remainingQty))} />
        {canChange && <KpiCard label="Custo produzido" hint="Ingredientes e mão-de-obra" tone="slate" icon={<HiOutlineBanknotes />} value={busy ? '…' : fmtMoney(p?.producedCost)} />}
      </KpiGrid>

      <Card className="mb-4">
        <FilterBar>
          {/* Day stepper: arrows, date and "Hoje" on one line that takes the full width on a phone. */}
          <div className="col-span-2 flex items-end gap-2">
            <Button variant="outline" icon={<HiChevronLeft />} title="Dia anterior" onClick={() => setDate(shift(date, -1))} />
            <Input label="Dia" type="date" value={date} onChange={(e) => e.target.value && setDate(e.target.value)} containerClassName="min-w-0 flex-1 sm:w-44 sm:flex-none" />
            <Button variant="outline" icon={<HiChevronRight />} title="Dia seguinte" onClick={() => setDate(shift(date, 1))} />
            <Button variant="outline" icon={null} onClick={() => setDate(today())}>Hoje</Button>
          </div>
          <div className="col-span-2 flex items-end gap-2">
          <Select label="Armazém" value={warehouseId ?? ''} containerClassName="min-w-0 flex-1 sm:w-56 sm:flex-none"
            onChange={(e) => setWarehouseId(e.target.value ? Number(e.target.value) : null)}
            options={(warehouses.data ?? []).filter((w) => w.id != null).map((w) => ({ value: w.id!, label: w.name ?? '' }))} />
          <Button variant="outline" icon={<HiArrowPath />} aria-label="Actualizar" onClick={() => { plan.refetch(); needs.refetch(); boms.refetch(); }} />
          </div>
          <span className="col-span-2 pb-2 text-sm text-muted sm:ml-2">
            {!p ? '' : p.id == null ? 'Sem plano para este dia' : closed ? `Dia fechado por ${p.closedBy ?? ''}` : 'Dia em produção'}
          </span>
        </FilterBar>
        {!warehouses.isLoading && (warehouses.data ?? []).length === 0 && <p className="mt-2 text-sm text-amber-600">Sem armazém: crie um armazém para planear a produção.</p>}
      </Card>

      <Tabs active={tab} onChange={setTab} tabs={[
        { id: 'plan', label: 'Plano do Dia', icon: <HiOutlineClipboardDocumentList /> },
        { id: 'needs', label: 'Matéria-Prima Necessária', icon: <HiOutlineTruck /> },
        { id: 'runs', label: 'Lotes Produzidos', icon: <HiOutlineFire /> },
        { id: 'recipes', label: 'Receitas', icon: <HiOutlineBookOpen /> },
      ]} />

      {plan.error ? <ErrorState error={plan.error} onRetry={() => plan.refetch()} /> : busy && warehouseId != null ? <Loading /> : (
        <>
          {tab === 'plan' && p && warehouseId != null && (
            <PlanTab key={`${warehouseId}-${date}-${p.id ?? 'new'}-${lines.length}`} plan={p} date={date} warehouseId={warehouseId}
              warehouseName={warehouseName} recipes={recipes} open={open} />
          )}
          {tab === 'needs' && <NeedsTab rows={needs.data ?? []} loading={needs.isLoading} />}
          {tab === 'runs' && <RunsTab rows={p?.runs ?? []} />}
          {tab === 'recipes' && <RecipesTab rows={recipes} loading={boms.isLoading} />}
        </>
      )}
    </>
  );
}

function PlanTab({ plan, date, warehouseId, warehouseName, recipes, open }: {
  plan: ProductionPlanDTO; date: string; warehouseId: number; warehouseName: string; recipes: BillOfMaterialsDTO[]; open: boolean;
}) {
  const canChange = useCanChangeRecords();
  const lines = plan.lines ?? [];
  const [rows, setRows] = useState<Row[]>(() => lines.map((l) => ({
    bomId: l.bomId!, productName: l.productName ?? '', bomName: l.bomName ?? '', planned: l.plannedQty != null ? String(l.plannedQty) : '',
  })));
  const [suggested, setSuggested] = useState<Map<number, number>>(new Map());
  const [selectedBom, setSelectedBom] = useState<number | null>(null);
  const [adding, setAdding] = useState(false);
  const [run, setRun] = useState<ProductionPlanLineDTO | null>(null);
  const [closing, setClosing] = useState(false);
  const lineByBom = new Map(lines.map((l) => [l.bomId, l]));
  const saved = plan.id != null;
  const selectedLine = selectedBom != null ? lineByBom.get(selectedBom) ?? null : null;

  const save = useAction((args: { rows: Row[]; message?: string }) => sectorProductionPlanApi.save({
    companyId: companyId(), warehouseId, planDate: date, notes: plan.notes ?? null,
    lines: args.rows.map((r) => ({ bomId: r.bomId, plannedQty: Math.max(0, parseNum(r.planned) ?? 0) })),
  }), {
    success: () => `Plano de produção de ${fmtDate(date)} para ${warehouseName} guardado.`,
    invalidate: [KEY],
  });
  const suggest = useAction(() => sectorProductionPlanApi.suggestions(date), {
    success: `Sugestão para ${fmtDate(date)} calculada pelas vendas do mesmo dia da semana. Ajuste e guarde o plano.`,
    onSuccess: (list) => {
      const map = new Map<number, number>();
      list.forEach((s) => s.bomId != null && map.set(s.bomId, s.suggestedQty ?? 0));
      setSuggested(map);
      setRows((current) => {
        const next = current.map((r) => {
          const v = map.get(r.bomId);
          return v != null && (parseNum(r.planned) ?? 0) === 0 ? { ...r, planned: String(v) } : r;
        });
        const present = new Set(next.map((r) => r.bomId));
        for (const s of list) {
          if (s.bomId == null || present.has(s.bomId) || !s.suggestedQty) continue;
          const bom = recipes.find((b) => b.id === s.bomId);
          if (!bom) continue;
          next.push({ bomId: bom.id!, productName: bom.finishedProductName ?? '', bomName: bom.name ?? '', planned: String(s.suggestedQty) });
        }
        return next;
      });
    },
  });

  const columns: Column<Row>[] = [
    { key: 'productName', header: 'Produto' },
    { key: 'bomName', header: 'Receita' },
    { key: 'suggested', header: 'Sugerido', align: 'right', render: (r) => qty(suggested.get(r.bomId)) },
    {
      key: 'planned', header: 'Planeado', align: 'right', sortable: false, render: (r) => (
        <Input value={r.planned} disabled={!open || !canChange} inputMode="decimal" className="w-24 text-right" onClick={(e) => e.stopPropagation()}
          onChange={(e) => setRows(rows.map((x) => (x.bomId === r.bomId ? { ...x, planned: e.target.value } : x)))} />
      ),
    },
    { key: 'produced', header: 'Produzido', align: 'right', render: (r) => qty(lineByBom.get(r.bomId)?.producedQty ?? 0) },
    { key: 'remaining', header: 'Falta', align: 'right', render: (r) => qty(lineByBom.get(r.bomId)?.remainingQty ?? parseNum(r.planned) ?? 0) },
    { key: 'leftover', header: 'Sobra', align: 'right', render: (r) => qty(lineByBom.get(r.bomId)?.leftoverQty ?? 0) },
    ...(canChange ? [{ key: 'cost', header: 'Custo/un.', align: 'right', render: (r) => fmtMoney(lineByBom.get(r.bomId)?.lastUnitCost) } as Column<Row>] : []),
  ];

  return (
    <>
      <DataTable columns={columns} rows={rows} rowKey={(r) => r.bomId} selectedKey={selectedBom} onRowClick={(r) => setSelectedBom(r.bomId)}
        search={false} pageSize={100}
        toolbar={canChange && <>
          <ActionMenu label="Acções">
            <Button variant="outline" icon={<HiOutlineLightBulb />} disabled={!open} loading={suggest.isPending}
              title="Média vendida no mesmo dia da semana nas últimas 4 semanas" onClick={() => suggest.mutate()}>Sugerir pelas Vendas</Button>
            <Button variant="outline" icon={<HiOutlinePlus />} disabled={!open} onClick={() => setAdding(true)}>Acrescentar Receita</Button>
            <Button variant="outline" icon={<HiOutlineLockClosed />} disabled={!open || !saved} title="Regista as sobras (abater ou vender amanhã) e fecha o dia"
              onClick={() => setClosing(true)}>Fechar o Dia</Button>
            <Button icon={<HiOutlineFire />} disabled={!open || !saved || !selectedLine}
              title="Regista um lote tirado do forno: consome ingredientes e dá entrada com validade" onClick={() => setRun(selectedLine)}>Apontar Produção</Button>
          </ActionMenu>
          <Button variant="success" disabled={!open} loading={save.isPending} onClick={() => save.mutate({ rows })}>Guardar Plano</Button>
        </>} />
      {!open && <p className="mt-2 text-sm text-muted"><Badge tone="slate">Fechado</Badge> Depois de fechado, o dia já não aceita lotes.</p>}

      {adding && <AddRecipeModal available={recipes.filter((b) => !rows.some((r) => r.bomId === b.id))} onClose={() => setAdding(false)}
        onAdd={(bom, q) => {
          const next = [...rows, { bomId: bom.id!, productName: bom.finishedProductName ?? '', bomName: bom.name ?? '', planned: String(q) }];
          setRows(next);
          setAdding(false);
          save.mutate({ rows: next, message: 'Receita acrescentada ao plano.' });
        }} />}
      {run && <RunModal plan={plan} line={run} onClose={() => setRun(null)} />}
      {closing && <CloseDayModal plan={plan} onClose={() => setClosing(false)} />}
    </>
  );
}

function AddRecipeModal({ available, onClose, onAdd }: { available: BillOfMaterialsDTO[]; onClose: () => void; onAdd: (b: BillOfMaterialsDTO, q: number) => void }) {
  const [bomId, setBomId] = useState<number | null>(available[0]?.id ?? null);
  const [quantity, setQuantity] = useState('');
  const [error, setError] = useState<string>();
  useEffect(() => {
    if (available.length === 0) { toast('Todas as receitas activas já estão no plano. Crie mais em Produção.'); onClose(); }
  }, [available.length, onClose]);
  const submit = () => {
    const q = parseNum(quantity);
    const bom = available.find((b) => b.id === bomId);
    if (!bom) return setError('Escolha a receita.');
    if (q == null || q <= 0) return setError('Indique a quantidade a produzir.');
    onAdd(bom, q);
  };
  return (
    <Modal open onClose={onClose} title="Acrescentar ao Plano" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button onClick={submit}>Guardar</Button></>}>
      <div className="form-flow">
        <p className="text-xs text-muted">Receita e quantidade a produzir</p>
        <Select label="Receita" value={bomId ?? ''} onChange={(e) => setBomId(Number(e.target.value))}
          options={available.map((b) => ({ value: b.id!, label: `${b.name ?? ''}  ·  ${b.finishedProductName ?? ''}` }))} />
        <Input label="Quantidade a produzir" inputMode="decimal" error={error} value={quantity} onChange={(e) => setQuantity(e.target.value)} />
      </div>
    </Modal>
  );
}

function RunModal({ plan, line, onClose }: { plan: ProductionPlanDTO; line: ProductionPlanLineDTO; onClose: () => void }) {
  const [key] = useState(() => `PD-${requestKey()}`);
  const [quantity, setQuantity] = useState((line.remainingQty ?? 0) > 0 ? String(line.remainingQty) : '');
  const [expiry, setExpiry] = useState(plan.planDate ? shift(plan.planDate, 1) : '');
  const [error, setError] = useState<string>();
  const record = useAction((q: number) => sectorProductionPlanApi.recordRun({
    companyId: companyId(), planLineId: line.id, quantity: q, expirationDate: expiry || null, requestKey: key,
  }), {
    success: (r) => `Lote ${r?.batchNumber ?? ''}: ${qty(r?.quantity)} de ${r?.productName ?? ''} a ${fmtMoney(r?.unitCost)} cada.`,
    invalidate: [KEY], onSuccess: onClose,
  });
  const submit = () => {
    const q = parseNum(quantity);
    if (q == null || q <= 0) return setError('Indique a quantidade produzida.');
    record.mutate(q);
  };
  return (
    <Modal open onClose={onClose} title="Apontar Produção" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={record.isPending} onClick={submit}>Registar Lote</Button></>}>
      <div className="form-flow text-sm">
        <p><b>{line.productName}</b> · receita {line.bomName}<br />Planeado {qty(line.plannedQty)} · já produzido {qty(line.producedQty)}</p>
        <p className="text-xs text-muted">Os ingredientes saem do stock pelo lote mais antigo e o produto entra com o lote do dia, a validade e o custo real.</p>
        <Input label="Quantidade tirada do forno" required inputMode="decimal" error={error} value={quantity} onChange={(e) => setQuantity(e.target.value)} autoFocus />
        <Input label="Validade do lote" type="date" value={expiry} onChange={(e) => setExpiry(e.target.value)} />
      </div>
    </Modal>
  );
}

function CloseDayModal({ plan, onClose }: { plan: ProductionPlanDTO; onClose: () => void }) {
  const lines = plan.lines ?? [];
  const [values, setValues] = useState<Record<number, { qty: string; writeOff: boolean }>>(
    () => Object.fromEntries(lines.map((l) => [l.id!, { qty: '0', writeOff: false }])),
  );
  const close = useAction(() => sectorProductionPlanApi.close(plan.id!, {
    companyId: companyId(),
    leftovers: lines.map((l) => ({ planLineId: l.id, quantity: parseNum(values[l.id!]?.qty) ?? 0, writeOff: !!values[l.id!]?.writeOff }))
      .filter((x) => (x.quantity ?? 0) > 0),
  }), { success: `Dia de produção ${fmtDate(plan.planDate)} fechado.`, invalidate: [KEY], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title={`Fechar o Dia ${fmtDate(plan.planDate)}`} size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" icon={<HiOutlineLockClosed />} loading={close.isPending} onClick={() => close.mutate()}>Fechar o Dia</Button></>}>
      <div className="space-y-3">
        <p className="text-sm">Indique o que sobrou de cada produto. Marque <b>Abater</b> para o que vai para o lixo (quebra por validade); o resto fica em stock para vender amanhã, com a remarcação das Validades. Depois de fechado, o dia já não aceita lotes.</p>
        <div className="overflow-x-auto"><table className="min-w-full text-sm">
          <thead className="text-xs uppercase text-muted"><tr><th className="py-1 text-left">Produto</th><th className="text-right">Produzido</th><th className="text-right">Sobra</th><th>Abater</th></tr></thead>
          <tbody className="divide-y divide-hairline">
            {lines.map((l) => (
              <tr key={l.id}>
                <td className="py-1.5">{l.productName}</td>
                <td className="text-right">{qty(l.producedQty)}</td>
                <td className="text-right">
                  <Input className="ml-auto w-24 text-right" inputMode="decimal" value={values[l.id!]?.qty ?? ''}
                    onChange={(e) => setValues({ ...values, [l.id!]: { ...values[l.id!], qty: e.target.value } })} />
                </td>
                <td className="text-center">
                  <Checkbox label="" checked={!!values[l.id!]?.writeOff} onChange={(v) => setValues({ ...values, [l.id!]: { ...values[l.id!], writeOff: v } })} />
                </td>
              </tr>
            ))}
          </tbody>
        </table></div>
      </div>
    </Modal>
  );
}

function NeedsTab({ rows, loading }: { rows: MaterialRequirementDTO[]; loading: boolean }) {
  const columns: Column<MaterialRequirementDTO>[] = [
    { key: 'productName', header: 'Matéria-prima' },
    { key: 'unit', header: 'Unid.', render: (n) => n.unit ?? '' },
    { key: 'required', header: 'Precisa', align: 'right', render: (n) => qty(n.required) },
    { key: 'inStock', header: 'Em stock', align: 'right', render: (n) => (n.inStock == null ? 'não controla' : qty(n.inStock)) },
    { key: 'shortage', header: 'Falta comprar', align: 'right', render: (n) => ((n.shortage ?? 0) > 0 ? <span className="font-semibold text-red-600">{qty(n.shortage)}</span> : '—') },
  ];
  return <Card title="Para o que falta produzir hoje" bodyClassName="p-0"><DataTable columns={columns} rows={rows} loading={loading} rowKey={(n, i) => n.productId ?? i} /></Card>;
}

function RunsTab({ rows }: { rows: ProductionRunDTO[] }) {
  const canChange = useCanChangeRecords();
  const time = (v: string | null | undefined) => (v ? new Date(v).toLocaleTimeString('pt-PT') : '');
  const columns: Column<ProductionRunDTO>[] = [
    { key: 'createdAt', header: 'Hora', render: (r) => time(r.createdAt) },
    { key: 'productName', header: 'Produto' },
    { key: 'quantity', header: 'Quantidade', align: 'right', render: (r) => qty(r.quantity) },
    { key: 'batchNumber', header: 'Lote' },
    { key: 'expirationDate', header: 'Validade', render: (r) => fmtDate(r.expirationDate) },
    ...(canChange ? [
      { key: 'totalCost', header: 'Custo total', align: 'right', render: (r) => fmtMoney(r.totalCost) },
      { key: 'unitCost', header: 'Custo/un.', align: 'right', render: (r) => fmtMoney(r.unitCost) },
    ] as Column<ProductionRunDTO>[] : []),
    { key: 'createdBy', header: 'Por' },
  ];
  return <Card title="Apontamentos do dia" bodyClassName="p-0"><DataTable columns={columns} rows={rows} /></Card>;
}

function RecipesTab({ rows, loading }: { rows: BillOfMaterialsDTO[]; loading: boolean }) {
  const canChange = useCanChangeRecords();
  const columns: Column<BillOfMaterialsDTO>[] = [
    { key: 'bomCode', header: 'Código' },
    { key: 'name', header: 'Receita' },
    { key: 'finishedProductName', header: 'Produto' },
    { key: 'baseQuantity', header: 'Rende', align: 'right', render: (b) => qty(b.baseQuantity) },
    { key: 'items', header: 'Ingredientes', align: 'right', value: (b) => b.items?.length ?? 0, render: (b) => fmtInt(b.items?.length ?? 0) },
    ...(canChange ? [{ key: 'totalEstimatedCost', header: 'Custo estimado', align: 'right', render: (b) => fmtMoney(b.totalEstimatedCost) } as Column<BillOfMaterialsDTO>] : []),
  ];
  return (
    <Card title="Receitas (fichas técnicas)" bodyClassName="p-0">
      <DataTable columns={columns} rows={rows} loading={loading} />
      <p className="px-4 py-2 text-xs text-muted">As receitas são as fichas técnicas (BOM) do módulo de Produção, onde se criam e editam.</p>
    </Card>
  );
}
