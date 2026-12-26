/** Alertas, Lotes & Validades e Movimentos & Rastreabilidade (StockAlertsPanel, StockBatchesPanel, StockMovementsCoordinator). */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArchiveBoxArrowDown, HiOutlineArrowPath, HiOutlineDocumentArrowDown, HiOutlinePrinter } from 'react-icons/hi2';
import { Badge, Button, Card, DataTable, Input, Modal, Pager, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { inventoryApi } from '@/api/modules/inventory';
import type { ProductBatchDTO, StockAlertDTO, StockMovementDTO } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtNumber } from '@/lib/format';
import { statusLabel } from '@/lib/labels';
import { BatchEntryModal } from './LevelsTab';
import { MASK, ProductPicker, WarehouseSelect, batchExpiry, batchNumber, daysUntil, toNum, useCompanyId, useProducts, useStockLock, useWarehouses, uuid } from './components';

const opts = (xs: string[]) => xs.map((x) => ({ value: x, label: x }));
const uniq = (xs: Array<string | null | undefined>) => [...new Set(xs.filter((x): x is string => !!x))].sort((a, b) => a.localeCompare(b, 'pt'));

/* ───────────── Alertas ───────────── */

export function AlertsTab() {
  const companyId = useCompanyId();
  const { hidden } = useStockLock();
  const out = useApi(['inventory', 'out-of-stock'], () => inventoryApi.findOutOfStockProducts(companyId), { enabled: companyId > 0 });
  const exp = useApi(['inventory', 'expiring', 30], () => inventoryApi.findExpiringBatches(companyId, 30), { enabled: companyId > 0 });
  const [outBu, setOutBu] = useState('');
  const [expBu, setExpBu] = useState('');
  const expired = (exp.data ?? []).filter((b) => b.expirationDate && daysUntil(b.expirationDate) < 0).length;
  const soon = (exp.data?.length ?? 0) - expired;
  return (
    <div className="grid gap-4 xl:grid-cols-2">
      <Card title="Artigos Esgotados" bodyClassName="p-0">
        <p className="px-4 pt-3 text-sm text-muted">{hidden ? 'Quantidades ocultas — stock trancado.' : `${out.data?.length ?? 0} artigo(s) sem stock.`}</p>
        <DataTable<StockAlertDTO> rows={(out.data ?? []).filter((a) => !outBu || (a.businessUnitName || '—') === outBu)} loading={out.isLoading} rowKey={(a) => a.productId ?? 0}
          toolbar={<Select value={outBu} onChange={(e) => setOutBu(e.target.value)} placeholder="Todos os negócios" options={opts(uniq((out.data ?? []).map((a) => a.businessUnitName)))} />}
          columns={[
            { key: 'sku', header: 'SKU' }, { key: 'name', header: 'Produto' },
            { key: 'currentStock', header: 'Stock', align: 'right', render: (a) => (hidden ? MASK : fmtNumber(a.currentStock ?? 0)) },
            { key: 'businessUnitName', header: 'Negócio', value: (a) => a.businessUnitName || '—' },
          ]} />
      </Card>
      <Card title="Lotes a Expirar (30 dias)" bodyClassName="p-0">
        <p className="px-4 pt-3 text-sm text-muted">{hidden ? 'Quantidades ocultas — stock trancado (visível só para administradores).' : `${expired} lote(s) expirado(s) · ${soon} a expirar em até 30 dias`}</p>
        <DataTable<ProductBatchDTO> rows={(exp.data ?? []).filter((b) => !expBu || b.businessUnitName === expBu)} loading={exp.isLoading}
          toolbar={<Select value={expBu} onChange={(e) => setExpBu(e.target.value)} placeholder="Todos os negócios" options={opts(uniq((exp.data ?? []).map((b) => b.businessUnitName)))} />}
          columns={[
            { key: 'sku', header: 'SKU' }, { key: 'productName', header: 'Produto' },
            { key: 'batchNumber', header: 'Lote', wideOnly: true, render: (b) => batchNumber(b.batchNumber) }, { key: 'warehouseName', header: 'Armazém', wideOnly: true },
            { key: 'expirationDate', header: 'Validade', render: (b) => fmtDate(b.expirationDate) },
            { key: 'days', header: 'Dias', align: 'right', value: (b) => (b.expirationDate ? daysUntil(b.expirationDate) : 0) },
            { key: 'quantity', header: 'Qtd', align: 'right', render: (b) => (hidden ? MASK : fmtNumber(b.quantity)) },
            { key: 'st', header: 'Estado', render: (b) => (b.expirationDate && daysUntil(b.expirationDate) < 0 ? <Badge tone="red">Expirado</Badge> : <Badge tone="amber">A expirar</Badge>) },
          ]} />
      </Card>
    </div>
  );
}

/* ───────────── Lotes & Validades ───────────── */

export function BatchesTab() {
  const companyId = useCompanyId();
  const { hidden } = useStockLock();
  const warehouses = useWarehouses();
  const q = useApi(['inventory', 'batches'], () => inventoryApi.findBatchesByCompany(companyId), { enabled: companyId > 0 });
  const [wh, setWh] = useState('');
  const [bu, setBu] = useState('');
  const [expF, setExpF] = useState('');
  const [entry, setEntry] = useState(false);
  const list = q.data ?? [];
  const days = (b: ProductBatchDTO) => { const e = batchExpiry(b.expirationDate); return e ? daysUntil(e) : null; };
  const rows = useMemo(() => list.filter((b) => {
    if (wh && b.warehouseId !== Number(wh)) return false;
    if (bu && (b.businessUnitName || '—') !== bu) return false;
    const d = days(b);
    switch (expF) {
      case '1': return d != null && d < 0;
      case '2': return d != null && d >= 0 && d <= 30;
      case '3': return d != null && d >= 0 && d <= 90;
      case '4': return d == null || d > 90;
      default: return true;
    }
  }), [list, wh, bu, expF]);
  const active = list.filter((b) => (b.quantity ?? 0) > 0);
  const expired = active.filter((b) => { const d = days(b); return d != null && d < 0; }).length;
  const soon = active.filter((b) => { const d = days(b); return d != null && d >= 0 && d <= 30; }).length;
  const statusOf = (b: ProductBatchDTO) => { const d = days(b); return d == null ? 'Sem validade' : d < 0 ? 'VENCIDO' : d <= 30 ? 'VENCE EM BREVE' : 'VÁLIDO'; };

  const exportPdf = async () => {
    if (!rows.length) { toast('Não existem lotes na vista actual.'); return; }
    const headers = ['SKU', 'Produto', 'Armazém', 'Lote', 'Validade', 'Dias', 'Quantidade', 'Estado', 'Negócio'];
    const data = rows.map((b) => [b.sku ?? '', b.productName ?? '', b.warehouseName ?? '', batchNumber(b.batchNumber), fmtDate(batchExpiry(b.expirationDate)),
      days(b) == null ? '—' : String(days(b)), hidden ? MASK : fmtNumber(b.quantity), statusOf(b), b.businessUnitName || '—']);
    try { await openBlob(inventoryApi.renderTable(companyId, { title: 'Lotes & Validades', headers, rows: data })); } catch (e) { toast.error(errorText(e)); }
  };

  return (
    <>
      {(expired > 0 || soon > 0) && <p className="mb-3 text-sm text-amber-700 dark:text-amber-300">{expired} lote(s) vencido(s) · {soon} a vencer em até 30 dias</p>}
      <DataTable<ProductBatchDTO> rows={rows} loading={q.isLoading} searchPlaceholder="SKU, produto ou lote…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={[{ value: '—', label: '—' }, ...opts(uniq(list.map((b) => b.businessUnitName)))]} />
          <Select value={wh} onChange={(e) => setWh(e.target.value)} placeholder="Todos os armazéns" options={(warehouses.data ?? []).map((w) => ({ value: w.id!, label: w.name ?? '' }))} />
          <Select value={expF} onChange={(e) => setExpF(e.target.value)} placeholder="Todas as validades"
            options={[{ value: '1', label: 'Vencidos' }, { value: '2', label: 'Vence em 30 dias' }, { value: '3', label: 'Vence em 90 dias' }, { value: '4', label: 'Mais de 90 dias' }]} />
          <Button variant="outline" icon={<HiOutlineDocumentArrowDown />} onClick={exportPdf}>Exportar PDF</Button>
          <Button variant="success" icon={<HiOutlineArchiveBoxArrowDown />} onClick={() => setEntry(true)}>Adicionar Lote/Validade</Button>
        </>}
        columns={[
          { key: 'sku', header: 'SKU' }, { key: 'productName', header: 'Produto' }, { key: 'warehouseName', header: 'Armazém' },
          { key: 'batchNumber', header: 'Lote', value: (b) => batchNumber(b.batchNumber) },
          { key: 'expirationDate', header: 'Validade', value: (b) => batchExpiry(b.expirationDate) ?? '', render: (b) => fmtDate(batchExpiry(b.expirationDate)) },
          { key: 'days', header: 'Dias', align: 'right', value: (b) => days(b) ?? 99999, render: (b) => days(b) ?? '—' },
          { key: 'quantity', header: 'Quantidade', align: 'right', render: (b) => (hidden ? MASK : fmtNumber(b.quantity)) },
          { key: 'st', header: 'Estado', value: statusOf, render: (b) => { const s = statusOf(b); return <Badge tone={s === 'VENCIDO' ? 'red' : s === 'VENCE EM BREVE' ? 'amber' : s === 'VÁLIDO' ? 'green' : 'slate'}>{s}</Badge>; } },
          { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (b) => b.businessUnitName || '—' },
        ]} />
      {entry && <BatchEntryModal preselected={null} onClose={() => setEntry(false)} />}
    </>
  );
}

/* ───────────── Movimentos & Rastreabilidade ───────────── */

const MOVE_TYPES: Record<string, string> = { Compra: 'PURCHASE', Entrada: 'ENTRY', Venda: 'SALE', 'Transferência': 'TRANSFER', Ajuste: 'ADJUST', 'Devolução': 'RETURN', Estorno: 'REVERS' };

export function MovementsTab() {
  const companyId = useCompanyId();
  const [page, setPage] = useState(0);
  const [size] = useState(50);
  const q = useApi(['inventory', 'movements', page, size], () => inventoryApi.getMovementsPageByCompany(companyId, page, size), { enabled: companyId > 0, placeholderData: (p) => p });
  const [product, setProduct] = useState('');
  const [type, setType] = useState('');
  const [bu, setBu] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [adjust, setAdjust] = useState(false);
  const items = q.data?.items ?? [];
  const rows = items.filter((m) => {
    if (product && m.productName !== product) return false;
    if (bu && m.businessUnitName !== bu) return false;
    if (type && !(m.movementType ?? '').toUpperCase().includes(MOVE_TYPES[type])) return false;
    const d = (m.movementDate ?? '').slice(0, 10);
    if (from && d < from) return false;
    if (to && d > to) return false;
    return true;
  });
  const fmtQty = (n?: number | null) => `${(n ?? 0) > 0 ? '+' : ''}${fmtNumber(n ?? 0)}`;
  const print = async () => {
    let title = 'Movimentos de Stock';
    if (product) title += ` — Artigo: ${product}`;
    if (from || to) title += ` (${from && to ? `${fmtDate(from)} a ${fmtDate(to)}` : from ? `desde ${fmtDate(from)}` : `até ${fmtDate(to)}`})`;
    const headers = ['Data', 'Artigo', 'Armazém', 'Qtd Movimentada', 'Tipo Mov.', 'Nº Lote', 'Nº Série', 'Descrição', 'Negócio'];
    const data = rows.map((m) => [fmtDateTime(m.movementDate), m.productName ?? '', m.warehouseName ?? '', fmtQty(m.quantity), statusLabel(m.movementType),
      batchNumber(m.batchNumber), m.serialNumber ?? '-', m.description ?? '', m.businessUnitName || '—']);
    try { await openBlob(inventoryApi.renderTable(companyId, { title, headers, rows: data })); } catch (e) { toast.error(errorText(e)); }
  };
  return (
    <>
      <DataTable<StockMovementDTO> rows={rows} loading={q.isLoading} pageSize={size} searchPlaceholder="Lote, série ou descrição…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={opts(uniq(items.map((m) => m.businessUnitName)))} />
          <Select value={product} onChange={(e) => setProduct(e.target.value)} placeholder="Todos os artigos" options={opts(uniq(items.map((m) => m.productName)))} />
          <Select value={type} onChange={(e) => setType(e.target.value)} placeholder="Todos os tipos" options={opts(Object.keys(MOVE_TYPES))} />
          <Input type="date" value={from} onChange={(e) => setFrom(e.target.value)} title="De" />
          <Input type="date" value={to} onChange={(e) => setTo(e.target.value)} title="Até" />
          <Button variant="outline" icon={<HiOutlineArrowPath />} onClick={() => q.refetch()} />
          <Button variant="outline" icon={<HiOutlinePrinter />} onClick={print}>Imprimir movimentos</Button>
          <Button icon={<HiOutlineArrowPath />} onClick={() => setAdjust(true)}>Ajuste / Inventário</Button>
        </>}
        columns={[
          { key: 'movementDate', header: 'Data', render: (m) => fmtDateTime(m.movementDate) },
          { key: 'productName', header: 'Artigo' }, { key: 'warehouseName', header: 'Armazém' },
          { key: 'quantity', header: 'Qtd Movimentada', align: 'right', render: (m) => <span className={(m.quantity ?? 0) < 0 ? 'text-red-600' : 'text-emerald-600'}>{fmtQty(m.quantity)}</span> },
          { key: 'movementType', header: 'Tipo Mov.', render: (m) => statusLabel(m.movementType) },
          { key: 'batchNumber', header: 'Nº Lote', value: (m) => batchNumber(m.batchNumber) },
          { key: 'serialNumber', header: 'Nº Série', wideOnly: true, value: (m) => m.serialNumber ?? '-' },
          { key: 'description', header: 'Descrição', wideOnly: true },
          { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (m) => m.businessUnitName || '—' },
        ]} />
      <Pager page={page} totalPages={q.data?.totalPages ?? 0} totalElements={q.data?.totalElements} onChange={setPage} />
      {adjust && <AdjustmentModal onClose={() => setAdjust(false)} />}
    </>
  );
}

function AdjustmentModal({ onClose }: { onClose: () => void }) {
  const companyId = useCompanyId();
  const products = useProducts();
  const warehouses = useWarehouses();
  const [productId, setProductId] = useState<number | null>(null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [counted, setCounted] = useState('');
  const [reason, setReason] = useState('Contagem física de inventário');
  const p = products.data?.find((x) => x.id === productId);
  const w = warehouses.data?.find((x) => x.id === warehouseId);
  const save = useAction(() => {
    if (!p || !w) throw new Error('Seleccione o artigo e o armazém.');
    const c = toNum(counted);
    if (c == null) throw new Error('Introduza uma quantidade válida.');
    if (!reason.trim()) throw new Error('Indique o motivo do ajuste.');
    return inventoryApi.adjustStock({ companyId, productId: p.id, warehouseId: w.id, countedQuantity: c, reason: reason.trim(), idempotencyKey: `ADJUST-${uuid()}` });
  }, { success: () => `Contagem de «${p?.name}» no armazém «${w?.name}» registada.`, invalidate: [['inventory'], ['stock']], onSuccess: onClose });
  return (
    <Modal open onClose={onClose} title="Contagem / Ajuste de Stock" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar ajuste</Button></>}>
      <p className="mb-3 text-sm text-muted">Acerte a quantidade física em stock.</p>
      <div className="form-flow">
        <ProductPicker products={products.data ?? []} value={productId} onChange={(x) => setProductId(x?.id ?? null)} label="Seleccionar Artigo" required />
        <WarehouseSelect warehouses={warehouses.data ?? []} value={warehouseId} onChange={setWarehouseId} label="Seleccionar Armazém" required />
        <Input label="Quantidade contada (unidades)" required inputMode="decimal" value={counted} onChange={(e) => setCounted(e.target.value)} />
        <Input label="Motivo / Descrição" required value={reason} onChange={(e) => setReason(e.target.value)} />
      </div>
    </Modal>
  );
}

export type { Column };
