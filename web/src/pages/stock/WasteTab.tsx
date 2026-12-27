/** Quebras & Desperdício — StockWastePanel (registos), StockWasteRadarView, StockWasteMetricsView, StockWasteRegistrationDialog. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineCheck, HiOutlineCube, HiOutlineCurrencyDollar, HiOutlineExclamationTriangle, HiOutlinePlus, HiOutlinePrinter, HiOutlineReceiptPercent, HiOutlineTrash, HiOutlineXMark } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, Input, KpiCard, KpiGrid, Modal, Select, Tabs, Textarea, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { useSelfApproval } from '@/hooks/useAccess';
import { errorText, openBlob } from '@/api/http';
import { stockWasteApi } from '@/api/modules/stockWaste';
import type { ExpiringBatchAlertDTO, StockWasteDTO, WasteReason } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber, fmtPercent, firstDayOfMonth, today } from '@/lib/format';
import { ProductPicker, WASTE_REASON_LABELS, WarehouseSelect, batchNumber, toNum, useCompanyId, useIsManager, useProducts, useWarehouses, uuid } from './components';

const STATUS: Record<string, [string, 'green' | 'amber' | 'red']> = {
  APPROVED: ['Aprovado', 'green'], PENDING_APPROVAL: ['Pendente Aprovação', 'amber'], REJECTED: ['Rejeitado', 'red'],
};
const APPROVAL_THRESHOLD = 2500;

export default function WasteTab() {
  const [sub, setSub] = useState('records');
  const [prefill, setPrefill] = useState<ExpiringBatchAlertDTO | null | undefined>(undefined);
  return (
    <>
      <Tabs tabs={[{ id: 'records', label: 'Registo de Quebras' }, { id: 'radar', label: 'Radar de Validades & Prevenção' }, { id: 'metrics', label: 'Métricas & Relatório Executivo' }]} active={sub} onChange={setSub} />
      {sub === 'records' && <Records onRegister={() => setPrefill(null)} />}
      {sub === 'radar' && <Radar onRegister={(b) => setPrefill(b)} />}
      {sub === 'metrics' && <Metrics />}
      {prefill !== undefined && <RegisterModal prefill={prefill} onClose={() => setPrefill(undefined)} />}
    </>
  );
}

function Records({ onRegister }: { onRegister: () => void }) {
  const companyId = useCompanyId();
  const manager = useIsManager();
  const q = useApi(['inventory', 'waste'], () => stockWasteApi.findByCompany(companyId, null), { enabled: companyId > 0 });
  const radar = useApi(['inventory', 'waste-radar', 30], () => stockWasteApi.getExpiringRadar(companyId, 30), { enabled: companyId > 0 });
  const [status, setStatus] = useState('');
  const [reason, setReason] = useState('');
  const [bu, setBu] = useState('');
  const selfApproval = useSelfApproval();
  const [deciding, setDeciding] = useState<{ w: StockWasteDTO; approve: boolean } | null>(null);
  const [notes, setNotes] = useState('');
  const list = q.data ?? [];
  const rows = useMemo(() => list.filter((w) => (!status || w.status === status) && (!reason || w.reason === reason) && (!bu || w.businessUnitName === bu)), [list, status, reason, bu]);
  const approved = list.filter((w) => w.status === 'APPROVED');
  const decide = useAction(() => {
    if (!deciding!.approve && !notes.trim()) throw new Error('Indique o motivo da rejeição.');
    return stockWasteApi.approve(deciding!.w.id!, deciding!.approve, notes.trim() || null);
  }, { success: () => `Quebra ${deciding?.approve ? 'aprovada' : 'rejeitada'}.`, invalidate: [['inventory'], ['stock']], onSuccess: () => setDeciding(null) });

  const columns: Column<StockWasteDTO>[] = [
    { key: 'id', header: 'ID' }, { key: 'createdAt', header: 'Data', render: (w) => fmtDateTime(w.createdAt) },
    { key: 'productName', header: 'Produto' }, { key: 'warehouseName', header: 'Armazém' },
    { key: 'batchNumber', header: 'Lote', wideOnly: true, value: (w) => batchNumber(w.batchNumber) },
    { key: 'reason', header: 'Motivo', value: (w) => (w.reason ? WASTE_REASON_LABELS[w.reason] : '—') },
    { key: 'quantity', header: 'Quantidade', align: 'right', render: (w) => fmtNumber(w.quantity) },
    { key: 'unitCost', header: 'Custo Unit.', wideOnly: true, align: 'right', render: (w) => fmtMoney(w.unitCost) },
    { key: 'totalCost', header: 'Total Perda', align: 'right', render: (w) => <b>{fmtMoney(w.totalCost)}</b> },
    { key: 'status', header: 'Estado', render: (w) => { const s = STATUS[w.status ?? ''] ?? [w.status ?? '—', 'amber']; return <Badge tone={s[1]}>{s[0]}</Badge>; } },
    { key: 'registeredBy', header: 'Registado Por' }, { key: 'approvedBy', header: 'Aprovado Por', wideOnly: true },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (w) => w.businessUnitName || '—' },
    { key: 'a', header: '', sortable: false, render: (w) => w.status === 'PENDING_APPROVAL' && manager && (
      <div className="flex gap-1">
        <Button size="xs" variant="success" icon={<HiOutlineCheck />} disabledReason={selfApproval(w.registeredBy)} onClick={() => { setNotes(''); setDeciding({ w, approve: true }); }}>Aprovar</Button>
        <Button size="xs" variant="danger" icon={<HiOutlineXMark />} disabledReason={selfApproval(w.registeredBy)} onClick={() => { setNotes(''); setDeciding({ w, approve: false }); }}>Rejeitar</Button>
      </div>
    ) },
  ];
  const bus = [...new Set(list.map((w) => w.businessUnitName).filter((x): x is string => !!x))].sort();
  return (
    <>
      <KpiGrid>
        <KpiCard label="Perda Financeira Total" value={fmtMoney(approved.reduce((a, w) => a + (w.totalCost ?? 0), 0))} hint="Custo acumulado (aprovadas)" tone="red" icon={<HiOutlineCurrencyDollar />} />
        <KpiCard label="Qtd Total Desperdiçada" value={fmtNumber(approved.reduce((a, w) => a + (w.quantity ?? 0), 0))} hint="Unidades abatidas de stock" tone="amber" icon={<HiOutlineCube />} />
        <KpiCard label="Pendentes de Aprovação" value={list.filter((w) => w.status === 'PENDING_APPROVAL').length} hint={`Perdas > ${fmtMoney(APPROVAL_THRESHOLD)}`} tone="blue" icon={<HiOutlineReceiptPercent />} />
        <KpiCard label="Lotes em Risco Iminente" value={(radar.data ?? []).filter((b) => b.daysUntilExpiration <= 7).length} hint="A vencer nos próximos 7 dias" tone="amber" icon={<HiOutlineExclamationTriangle />} />
      </KpiGrid>
      <DataTable columns={columns} rows={rows} loading={q.isLoading} searchPlaceholder="Pesquisar por produto, armazém, lote ou registador…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={bus.map((b) => ({ value: b, label: b }))} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados" options={Object.entries(STATUS).map(([v, [l]]) => ({ value: v, label: l }))} />
          <Select value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Todos os motivos" options={Object.entries(WASTE_REASON_LABELS).map(([v, l]) => ({ value: v, label: l }))} />
          <Button variant="success" icon={<HiOutlinePlus />} onClick={onRegister}>Registar Quebra</Button>
        </>} />
      <Modal open={!!deciding} onClose={() => setDeciding(null)} title={deciding?.approve ? 'Aprovar Registo de Quebra' : 'Rejeitar Registo de Quebra'} size="sm"
        footer={<><Button variant="outline" onClick={() => setDeciding(null)}>Cancelar</Button>
          <Button variant={deciding?.approve ? 'success' : 'danger'} loading={decide.isPending} disabledReason={selfApproval(deciding?.w.registeredBy)} onClick={() => decide.mutate()}>{deciding?.approve ? 'Aprovar' : 'Rejeitar'}</Button></>}>
        <p className="mb-2 text-sm text-muted">Quebra de {fmtNumber(deciding?.w.quantity)} × «{deciding?.w.productName}». {deciding?.approve ? 'O stock será abatido no sistema.' : ''}</p>
        <Textarea label={deciding?.approve ? 'Notas (opcional)' : 'Motivo da rejeição'} required={!deciding?.approve} value={notes} onChange={(e) => setNotes(e.target.value)} />
      </Modal>
    </>
  );
}

const URGENCY = [
  { id: 'exp', label: 'Vencidos', test: (d: number) => d < 0 }, { id: 'crit', label: 'Crítico (até 3 dias)', test: (d: number) => d >= 0 && d <= 3 },
  { id: 'high', label: 'Alto (até 7 dias)', test: (d: number) => d > 3 && d <= 7 }, { id: 'med', label: 'Médio (até 15 dias)', test: (d: number) => d > 7 && d <= 15 },
  { id: 'att', label: 'Atenção (até 30 dias)', test: (d: number) => d > 15 && d <= 30 },
];
const urgencyLabel = (d: number) => (d < 0 ? 'VENCIDO' : d <= 3 ? 'CRÍTICO' : d <= 7 ? 'ALTO' : d <= 15 ? 'MÉDIO' : 'ATENÇÃO');

function Radar({ onRegister }: { onRegister: (b: ExpiringBatchAlertDTO) => void }) {
  const companyId = useCompanyId();
  const q = useApi(['inventory', 'waste-radar', 30], () => stockWasteApi.getExpiringRadar(companyId, 30), { enabled: companyId > 0 });
  const [u, setU] = useState('');
  const test = URGENCY.find((x) => x.id === u)?.test;
  return (
    <DataTable<ExpiringBatchAlertDTO> rows={(q.data ?? []).filter((b) => !test || test(b.daysUntilExpiration))} loading={q.isLoading} rowKey={(b) => b.batchId ?? 0}
      searchPlaceholder="Pesquisar por lote, produto, armazém…"
      toolbar={<Select value={u} onChange={(e) => setU(e.target.value)} placeholder="Todas as Urgências" options={URGENCY.map((x) => ({ value: x.id, label: x.label }))} />}
      columns={[
        { key: 'batchNumber', header: 'Lote', value: (b) => batchNumber(b.batchNumber) }, { key: 'productName', header: 'Produto' },
        { key: 'categoryName', header: 'Categoria' }, { key: 'warehouseName', header: 'Armazém' },
        { key: 'quantity', header: 'Qtd Disponível', align: 'right', render: (b) => fmtNumber(b.quantity) },
        { key: 'unitCost', header: 'Custo Unit.', align: 'right', render: (b) => fmtMoney(b.unitCost) },
        { key: 'potentialLossValue', header: 'Perda Estimada', align: 'right', render: (b) => fmtMoney(b.potentialLossValue) },
        { key: 'expirationDate', header: 'Data Validade', render: (b) => fmtDate(b.expirationDate) },
        { key: 'daysUntilExpiration', header: 'Dias Restantes', align: 'right' },
        { key: 'u', header: 'Urgência', value: (b) => urgencyLabel(b.daysUntilExpiration), render: (b) => { const l = urgencyLabel(b.daysUntilExpiration); return <Badge tone={l === 'VENCIDO' || l === 'CRÍTICO' ? 'red' : l === 'ATENÇÃO' ? 'blue' : 'amber'}>{l}</Badge>; } },
        { key: 'a', header: '', sortable: false, render: (b) => <Button size="xs" variant="danger" icon={<HiOutlineTrash />} onClick={() => onRegister(b)}>Registar Quebra</Button> },
      ]} />
  );
}

function Metrics() {
  const companyId = useCompanyId();
  const [start, setStart] = useState(firstDayOfMonth());
  const [end, setEnd] = useState(today());
  const [range, setRange] = useState({ start, end });
  const q = useApi(['inventory', 'waste-summary', range.start, range.end], () => stockWasteApi.getSummary(companyId, range.start, range.end), { enabled: companyId > 0 });
  const s = q.data;
  const pdf = async () => { try { await openBlob(stockWasteApi.renderReportPdf(companyId, range.start, range.end)); } catch (e) { toast.error(errorText(e)); } };
  const entries = (m?: Record<string, number> | null) => Object.entries(m ?? {}).map(([k, v]) => ({ k, v })).sort((a, b) => b.v - a.v);
  return (
    <>
      <Card className="mb-4" bodyClassName="flex flex-wrap items-end gap-3">
        <Input label="Data Início" type="date" value={start} onChange={(e) => setStart(e.target.value)} />
        <Input label="Data Fim" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        <Button onClick={() => setRange({ start, end })}>Filtrar Período</Button>
        <Button variant="outline" icon={<HiOutlinePrinter />} onClick={pdf}>Imprimir Relatório Oficial PDF</Button>
      </Card>
      <KpiGrid>
        <KpiCard label="Perda Financeira Total" value={fmtMoney(s?.totalWasteCost ?? 0)} tone="red" />
        <KpiCard label="Qtd Total Desperdiçada" value={fmtNumber(s?.totalWasteQuantity ?? 0)} tone="amber" />
        <KpiCard label="Rácio de Quebra s/ Vendas" value={fmtPercent(s?.wasteRatePercentage ?? 0, 2)} hint="Meta recomendada: < 1.5%" tone="blue" />
        <KpiCard label="Registos no Período" value={s?.totalRecordsCount ?? 0} hint={`Vendas: ${fmtMoney(s?.totalRevenueInPeriod ?? 0)}`} tone="slate" />
      </KpiGrid>
      <div className="grid gap-4 lg:grid-cols-2">
        <Card title="Perdas por Motivo" bodyClassName="p-0">
          <DataTable search={false} dense rows={entries(s?.costByReason)} rowKey={(r) => r.k} columns={[
            { key: 'k', header: 'Motivo de Quebra', render: (r) => WASTE_REASON_LABELS[r.k as WasteReason] ?? r.k },
            { key: 'v', header: 'Custo Total (MT)', align: 'right', render: (r) => fmtMoney(r.v) }]} />
        </Card>
        <Card title="Perdas por Categoria de Produto" bodyClassName="p-0">
          <DataTable search={false} dense rows={entries(s?.costByCategory)} rowKey={(r) => r.k} columns={[
            { key: 'k', header: 'Categoria' }, { key: 'v', header: 'Custo Total (MT)', align: 'right', render: (r) => fmtMoney(r.v) }]} />
        </Card>
      </div>
    </>
  );
}

function RegisterModal({ prefill, onClose }: { prefill: ExpiringBatchAlertDTO | null; onClose: () => void }) {
  const companyId = useCompanyId();
  const products = useProducts();
  const warehouses = useWarehouses();
  const [warehouseId, setWarehouseId] = useState<number | null>(prefill?.warehouseId ?? null);
  const [productId, setProductId] = useState<number | null>(prefill?.productId ?? null);
  const [qty, setQty] = useState(prefill?.quantity != null ? String(prefill.quantity) : '');
  const [reason, setReason] = useState<WasteReason>(prefill ? 'EXPIRED' : 'DAMAGED');
  const [notes, setNotes] = useState(prefill ? `Quebra por validade expirada / crítica (Lote: ${prefill.batchNumber})` : '');
  const p = products.data?.find((x) => x.id === productId);
  const unitCost = p?.purchasePrice ?? p?.unitPrice ?? prefill?.unitCost ?? 0;
  const cost = (toNum(qty) ?? 0) * unitCost;
  const save = useAction(() => {
    if (!warehouseId || !p) throw new Error('Seleccione o armazém e o produto.');
    const q = toNum(qty);
    if (q == null || q <= 0) throw new Error('A quantidade deve ser superior a zero.');
    return stockWasteApi.register({
      companyId, warehouseId, productId: p.id, batchId: prefill?.batchId ?? null, quantity: q, reason, notes: notes.trim(), idempotencyKey: `WASTE-${uuid()}`,
    });
  }, {
    success: (r) => (r.status === 'PENDING_APPROVAL' ? "Registo guardado com estado 'Pendente Aprovação' por exceder a alçada." : `Quebra de ${fmtNumber(r.quantity)} × «${r.productName}» registada.`),
    invalidate: [['inventory'], ['stock']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Registar Quebra de Stock" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="danger" loading={save.isPending} onClick={() => save.mutate()}>Registar Quebra</Button></>}>
      <p className="mb-3 text-sm text-muted">Abate de mercadoria danificada, vencida ou avariada.</p>
      <div className="form-flow">
        <WarehouseSelect warehouses={warehouses.data ?? []} value={warehouseId} onChange={setWarehouseId} required />
        <ProductPicker products={products.data ?? []} value={productId} onChange={(x) => setProductId(x?.id ?? null)} label="Produto" required disabled={!!prefill} />
        <Input label="Quantidade (unidades)" required inputMode="decimal" value={qty} onChange={(e) => setQty(e.target.value)} />
        <Select label="Motivo" value={reason} onChange={(e) => setReason(e.target.value as WasteReason)} options={Object.entries(WASTE_REASON_LABELS).map(([v, l]) => ({ value: v, label: l }))} />
        <Input label="Observações" value={notes} onChange={(e) => setNotes(e.target.value)} />
        <div className="rounded-lg bg-thead p-3 text-sm">
          <div>Custo Estimado: <b>{fmtMoney(cost)}</b></div>
          <div className={cost > APPROVAL_THRESHOLD ? 'text-amber-600' : 'text-muted'}>
            {cost > APPROVAL_THRESHOLD ? 'Atenção: Custo excede 2.500 MT. Ficará pendente de aprovação.' : 'Perdas > 2.500,00 MT requerem aprovação formal da gerência.'}
          </div>
        </div>
      </div>
    </Modal>
  );
}
