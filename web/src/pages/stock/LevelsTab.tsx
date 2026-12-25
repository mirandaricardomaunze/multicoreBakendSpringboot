/** Níveis de Stock — StockPanel.buildLevelsTab, StockLevelsFilter, StockProductDetailDialog, StockBatchEntryDialog, StockReportsCoordinator. */
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineIdentification, HiOutlinePencil, HiOutlinePlus, HiOutlinePrinter, HiOutlineTag, HiOutlineBookOpen, HiOutlineArchiveBoxArrowDown } from 'react-icons/hi2';
import { Badge, Button, ConfirmDialog, DataTable, DetailList, Input, Modal, Select, Tabs, type Column, ActionMenu } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { inventoryApi } from '@/api/modules/inventory';
import type { ProductDTO, StockDTO } from '@/contracts/generated';
import { fmtDate, fmtMoney, fmtNumber } from '@/lib/format';
import { ProductFormModal } from './ProductForm';
import {
  LabelsDialog, MASK, ProductPicker, WarehouseSelect, batchExpiry, batchNumber, daysUntil, toNum, useCompanyId, useProducts, useStockLock, useWarehouses, uuid,
} from './components';

const stateOf = (s: StockDTO) => {
  const q = s.quantity ?? 0;
  if (q <= 0) return 'ESGOTADO';
  if ((s.minStock ?? 0) > 0 && q < (s.minStock ?? 0)) return 'BAIXO';
  return 'EM STOCK';
};

export default function LevelsTab() {
  const companyId = useCompanyId();
  const lock = useStockLock();
  const stocks = useApi(['inventory', 'stocks'], () => inventoryApi.getStocksByCompany(companyId), { enabled: companyId > 0 });
  const warehouses = useWarehouses();
  const products = useProducts();
  const [wh, setWh] = useState('');
  const [status, setStatus] = useState('');
  const [bu, setBu] = useState('');
  const [cat, setCat] = useState('');
  const [form, setForm] = useState<{ mode: 'create' | 'edit'; id?: number | null } | null>(null);
  const [detail, setDetail] = useState<ProductDTO | null>(null);
  const [batchFor, setBatchFor] = useState<{ product: ProductDTO | null } | null>(null);
  const [askInitial, setAskInitial] = useState<ProductDTO | null>(null);
  const [labels, setLabels] = useState<ProductDTO[] | null>(null);

  const list = stocks.data ?? [];
  const categories = [...new Set(list.map((s) => s.categoryName).filter((x): x is string => !!x))].sort((a, b) => a.localeCompare(b, 'pt'));
  const bus = [...new Set(list.map((s) => s.businessUnitName).filter((x): x is string => !!x))].sort((a, b) => a.localeCompare(b, 'pt'));
  const rows = useMemo(() => list.filter((s) => {
    if (wh && s.warehouseId !== Number(wh)) return false;
    if (cat && (s.categoryName ?? '').toLowerCase() !== cat.toLowerCase()) return false;
    if (bu === '__none') { if (s.businessUnitName) return false; } else if (bu && s.businessUnitName !== bu) return false;
    const q = s.quantity ?? 0;
    switch (status) {
      case '1': return q > 0;
      case '2': return q > 0 && q < 5;
      case '3': return q <= 0;
      case '4': return s.tracksExpiry;
      case '5': return !s.tracksExpiry;
      default: return true;
    }
  }), [list, wh, cat, bu, status]);

  const productById = (id?: number | null) => products.data?.find((p) => p.id === id) ?? null;
  const openDetail = (id?: number | null) => { const p = productById(id); if (p) setDetail(p); else toast.error('Artigo não encontrado no catálogo.'); };
  const hide = lock.hidden;

  const columns: Column<StockDTO>[] = [
    { key: 'barcode', header: 'Código de Barras', value: (s) => s.barcode ?? '—', wideOnly: true },
    { key: 'sku', header: 'SKU', value: (s) => s.sku ?? s.reference ?? '' },
    { key: 'productName', header: 'Nome do Produto' },
    { key: 'warehouseName', header: 'Armazém' },
    { key: 'businessUnitName', header: 'Negócio', value: (s) => s.businessUnitName || '—', wideOnly: true },
    { key: 'quantity', header: 'Qtd Unidades', align: 'right', value: (s) => s.quantity ?? 0, render: (s) => (hide ? MASK : fmtNumber(s.quantity ?? 0)) },
    { key: 'boxes', header: 'Qtd Caixas', align: 'right', wideOnly: true, value: (s) => (s.quantity ?? 0) / Math.max(1, s.unitsPerBox), render: (s) => (hide ? MASK : s.unitsPerBox <= 1 ? '—' : fmtNumber(Math.round(((s.quantity ?? 0) / s.unitsPerBox) * 100) / 100)) },
    { key: 'unitPrice', header: 'Preço (cx)', align: 'right', render: (s) => fmtMoney(s.unitPrice ?? 0) },
    { key: 'state', header: 'Estado', value: stateOf, render: (s) => (hide ? MASK : <Badge tone={stateOf(s) === 'ESGOTADO' ? 'red' : stateOf(s) === 'BAIXO' ? 'amber' : 'green'}>{stateOf(s)}</Badge>) },
    { key: 'tracksExpiry', header: 'Validade', value: (s) => (s.tracksExpiry ? 'Perecível' : 'Sem validade') },
    {
      key: 'a', header: '', align: 'right', sortable: false, render: (s) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlineIdentification />} onClick={() => openDetail(s.productId)}>Ficha</Button>
          <Button size="xs" variant="ghost" icon={<HiOutlinePencil />} onClick={() => setForm({ mode: 'edit', id: s.productId })} title="Editar produto" />
        </div>
      ),
    },
  ];

  const printInventory = async () => {
    if (!rows.length) { toast('A listagem de stock está vazia.'); return; }
    try { await openBlob(inventoryApi.renderInventoryReport(companyId, wh ? Number(wh) : null)); } catch (e) { toast.error(errorText(e)); }
  };
  const printBook = async () => {
    try { await openBlob(inventoryApi.renderValuedInventoryBook(companyId, new Date().getFullYear())); } catch (e) { toast.error(errorText(e)); }
  };

  return (
    <>
      <DataTable columns={columns} rows={rows} loading={stocks.isLoading} rowKey={(s) => s.id ?? `${s.productId}-${s.warehouseId}`} searchPlaceholder="Pesquisar por SKU ou nome…"
        onRowClick={(s) => openDetail(s.productId)}
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={[...bus.map((b) => ({ value: b, label: b })), { value: '__none', label: 'Sem Linha (Livre)' }]} />
          <Select value={wh} onChange={(e) => setWh(e.target.value)} placeholder="Todos os armazéns" options={(warehouses.data ?? []).map((w) => ({ value: w.id!, label: w.name ?? '' }))} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: '1', label: 'Disponível' }, { value: '2', label: 'Stock baixo (< 5)' }, { value: '3', label: 'Sem stock' }, { value: '4', label: 'Perecíveis' }, { value: '5', label: 'Sem validade' }]} />
          <Select value={cat} onChange={(e) => setCat(e.target.value)} placeholder="Todas as categorias" options={categories.map((c) => ({ value: c, label: c }))} />
          {/* One group, so the menu never wraps alone onto a second line. */}
          <div className="flex gap-2">
          <ActionMenu label="Mais">
            <Button variant="outline" icon={<HiOutlinePrinter />} onClick={printInventory}>Inventário</Button>
            <Button variant="outline" icon={<HiOutlineBookOpen />} onClick={printBook}>Livro Valorizado</Button>
            <Button variant="outline" icon={<HiOutlineTag />} onClick={() => setLabels(products.data ?? [])}>Etiquetas</Button>
            <Button variant="outline" icon={<HiOutlineArchiveBoxArrowDown />} onClick={() => setBatchFor({ product: null })}>Entrada de Lote</Button>
          </ActionMenu>
          <Button variant="success" icon={<HiOutlinePlus />} onClick={() => setForm({ mode: 'create' })}>Registar Produto</Button>
          </div>
        </>} />

      {form && <ProductFormModal mode={form.mode} productId={form.id} onClose={() => setForm(null)} onCreated={(p) => setAskInitial(p)} />}
      <ConfirmDialog open={!!askInitial} onClose={() => setAskInitial(null)} tone="primary" title="Adicionar Stock Inicial" confirmLabel="Adicionar Stock"
        message={`Produto «${askInitial?.name}» registado. Deseja adicionar stock inicial agora?`}
        onConfirm={() => { setBatchFor({ product: askInitial }); setAskInitial(null); }} />
      {detail && <ProductDetailModal product={detail} stocks={list} hide={hide} onClose={() => setDetail(null)}
        onEdit={() => { setForm({ mode: 'edit', id: detail.id }); setDetail(null); }}
        onLabels={() => { setLabels([detail]); setDetail(null); }} />}
      {batchFor && <BatchEntryModal preselected={batchFor.product} onClose={() => setBatchFor(null)} />}
      <LabelsDialog open={!!labels} onClose={() => setLabels(null)} products={labels ?? []} />
    </>
  );
}

function ProductDetailModal({ product, stocks, hide, onClose, onEdit, onLabels }: {
  product: ProductDTO; stocks: StockDTO[]; hide: boolean; onClose: () => void; onEdit: () => void; onLabels: () => void;
}) {
  const companyId = useCompanyId();
  const batches = useApi(['inventory', 'batches'], () => inventoryApi.findBatchesByCompany(companyId), { enabled: companyId > 0 });
  const [tab, setTab] = useState('specs');
  const mine = stocks.filter((s) => s.productId === product.id);
  const total = mine.reduce((a, s) => a + (s.quantity ?? 0), 0);
  const min = product.minStock ?? 0;
  const status = total <= 0 ? ['Esgotado', 'red'] as const : total < min ? ['Stock Baixo', 'amber'] as const : ['Em Stock', 'green'] as const;
  const boxWeight = product.grossUnitWeightKg ? product.grossUnitWeightKg * product.unitsPerBox : null;
  return (
    <Modal open onClose={onClose} title={`Ficha do Artigo — ${product.name}`} size="lg"
      footer={<><Button variant="outline" icon={<HiOutlinePencil />} onClick={onEdit} className="mr-auto">Editar Artigo</Button>
        <Button variant="outline" icon={<HiOutlineTag />} onClick={onLabels}>Gerar Etiqueta</Button><Button variant="outline" onClick={onClose}>Fechar</Button></>}>
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Badge tone="blue">SKU: {product.sku}</Badge>
        {product.reference && <Badge>Ref: {product.reference}</Badge>}
        {product.barcode && <Badge>EAN: {product.barcode}</Badge>}
        {product.categoryName && <Badge tone="amber">{product.categoryName}</Badge>}
        {!hide && <span className="ml-auto"><Badge tone={status[1]}>{status[0]}</Badge></span>}
      </div>
      <div className="mb-4 grid grid-cols-2 gap-3 text-sm sm:grid-cols-4">
        <div><div className="text-xs text-muted">Preço de venda (cx)</div><b>{fmtMoney(product.unitPrice)}</b></div>
        <div><div className="text-xs text-muted">Preço de compra</div><b>{fmtMoney(product.purchasePrice)}</b></div>
        <div><div className="text-xs text-muted">IVA</div><b>{product.taxRateLabel ?? '—'}</b></div>
        <div><div className="text-xs text-muted">Stock total (un)</div><b>{hide ? MASK : fmtNumber(total)}</b></div>
      </div>
      <Tabs tabs={[{ id: 'specs', label: 'Especificações & Logística' }, { id: 'wh', label: 'Saldos por Armazém' }, { id: 'lots', label: 'Lotes & Validades' }]} active={tab} onChange={setTab} />
      {tab === 'specs' && <DetailList items={[
        ['Tipo de Venda Comercial', product.saleType === 'WEIGHT' ? 'Venda ao Peso (Balança / Kg)' : 'Venda por Unidade'],
        ['Rastreio Físico de Stock', product.stockTracked ? 'Activo (Controlo rigoroso)' : 'Inactivo (Serviço / Sem stock)'],
        ['Stock Mínimo de Alerta', `${fmtNumber(min)} unidades`],
        ['Embalagens Intermédias por Caixa', product.packagesPerBox],
        ['Unidades por Embalagem', product.unitsPerPackage],
        ['Total de Unidades por Caixa', product.unitsPerBox],
        ['Peso Líquido Unitário', product.netUnitWeightKg != null ? `${product.netUnitWeightKg} kg` : '—'],
        ['Peso Bruto Unitário', product.grossUnitWeightKg != null ? `${product.grossUnitWeightKg} kg` : '—'],
        ['Peso Total da Caixa Fechada', boxWeight ? `${fmtNumber(boxWeight)} kg` : '—'],
        ['Perecível', product.tracksExpiry ? `Sim${product.shelfLifeDays ? ` (${product.shelfLifeDays} dias)` : ''}` : 'Não'],
        ['Descrição / Notas Técnicas', product.description || 'Sem notas adicionais.'],
      ]} />}
      {tab === 'wh' && <DataTable search={false} dense rows={mine} columns={[
        { key: 'warehouseName', header: 'Armazém' },
        { key: 'quantity', header: 'Unidades em Stock', align: 'right', render: (s) => (hide ? MASK : fmtNumber(s.quantity ?? 0)) },
        { key: 'boxes', header: 'Caixas Calculadas', align: 'right', render: (s) => (hide ? MASK : fmtNumber(Math.floor((s.quantity ?? 0) / Math.max(1, s.unitsPerBox || product.unitsPerBox)))) },
        { key: 'minStock', header: 'Stock Mínimo', align: 'right', render: (s) => fmtNumber(s.minStock ?? 0) },
        { key: 'st', header: 'Estado', render: (s) => (hide ? MASK : (s.quantity ?? 0) <= 0 ? 'Esgotado' : (s.quantity ?? 0) < (s.minStock ?? 0) ? 'Baixo' : 'Disponível') },
      ]} />}
      {tab === 'lots' && <DataTable search={false} dense loading={batches.isLoading} rows={(batches.data ?? []).filter((b) => b.productId === product.id)} columns={[
        { key: 'batchNumber', header: 'Lote', render: (b) => batchNumber(b.batchNumber) },
        { key: 'warehouseName', header: 'Armazém' },
        { key: 'exp', header: 'Validade', render: (b) => fmtDate(batchExpiry(b.expirationDate)) },
        { key: 'days', header: 'Dias Restantes', align: 'right', render: (b) => { const e = batchExpiry(b.expirationDate); return e ? `${daysUntil(e)} d` : '—'; } },
        { key: 'quantity', header: 'Quantidade', align: 'right', render: (b) => (hide ? MASK : fmtNumber(b.quantity)) },
        { key: 'st', header: 'Estado', render: (b) => { const e = batchExpiry(b.expirationDate); if (!e) return 'Sem validade'; const d = daysUntil(e); return d < 0 ? 'Expirado' : d <= 30 ? 'Crítico' : 'Válido'; } },
      ]} />}
    </Modal>
  );
}

/** StockBatchEntryDialog — entrada de stock (movimento ENTRY) com lote/validade. */
export function BatchEntryModal({ preselected, onClose }: { preselected: ProductDTO | null; onClose: () => void }) {
  const products = useProducts();
  const warehouses = useWarehouses();
  const [productId, setProductId] = useState<number | null>(preselected?.id ?? null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [boxes, setBoxes] = useState('0');
  const [packs, setPacks] = useState('0');
  const [loose, setLoose] = useState('0');
  const [expiry, setExpiry] = useState('');
  const [batch, setBatch] = useState('');
  const [serial, setSerial] = useState('');
  const [desc, setDesc] = useState('Entrada de lote/validade');
  const p = products.data?.find((x) => x.id === productId) ?? null;
  const upp = Math.max(1, p?.unitsPerPackage ?? 1), upb = Math.max(1, p?.unitsPerBox ?? 1), ppb = Math.max(1, p?.packagesPerBox ?? 1);
  const int = (v: string) => Math.max(0, Number.parseInt(v, 10) || 0);
  const total = int(boxes) * upb + int(packs) * upp + Math.max(0, toNum(loose) ?? 0);
  const wid = warehouseId ?? warehouses.data?.[0]?.id ?? null;

  const save = useAction(() => {
    if (!p || !wid) throw new Error('Seleccione o produto e o armazém.');
    if (int(packs) >= p.packagesPerBox && p.packagesPerBox > 0) throw new Error('As embalagens soltas devem ser inferiores a uma caixa.');
    if ((toNum(loose) ?? 0) >= p.unitsPerPackage && p.unitsPerPackage > 0) throw new Error('As unidades soltas devem ser inferiores a uma embalagem.');
    if (total <= 0) throw new Error('Indique uma quantidade maior que zero em caixas, embalagens e/ou unidades.');
    if (!expiry && p.tracksExpiry) throw new Error(`'${p.name}' é perecível. Introduza a validade.`);
    if (expiry && daysUntil(expiry) < 0) throw new Error('Não é possível dar entrada de um lote já vencido. Verifique a data de validade.');
    return inventoryApi.registerMovement({
      productId: p.id, warehouseId: wid, quantity: total, movementType: 'ENTRY', batchNumber: batch.trim() || null,
      serialNumber: serial.trim() || null, description: desc.trim(), expirationDate: expiry || null, idempotencyKey: `MOVEMENT-${uuid()}`,
    });
  }, {
    success: () => `Entrada de ${fmtNumber(total)} un de «${p?.name}» registada em ${warehouses.data?.find((w) => w.id === wid)?.name ?? ''}.`,
    invalidate: [['inventory'], ['stock']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Adicionar Lote / Validade" size="md"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar entrada</Button></>}>
      <p className="mb-3 text-sm text-muted">Registe a entrada; a validade só é necessária para perecíveis (FEFO).</p>
      <div className="form-flow">
        <ProductPicker products={products.data ?? []} value={productId} onChange={(x) => setProductId(x?.id ?? null)} label="Produto" required />
        <WarehouseSelect warehouses={warehouses.data ?? []} value={wid} onChange={setWarehouseId} required />
        <div className="form-flow">
          <Input label="Nº de Caixas" inputMode="numeric" value={boxes} onChange={(e) => setBoxes(e.target.value)} />
          <Input label="Embalagens soltas" inputMode="numeric" value={packs} onChange={(e) => setPacks(e.target.value)} />
          <Input label="Unidades soltas" inputMode="decimal" value={loose} onChange={(e) => setLoose(e.target.value)} />
        </div>
        <p className="text-xs text-muted">Composição da caixa: {ppb} emb/cx × {upp} un/emb = {upb} un/cx · <b>Total: {fmtNumber(total)} unidades</b></p>
        <div className="form-flow">
          <Input label="Validade" type="date" value={expiry} onChange={(e) => setExpiry(e.target.value)} hint={p?.tracksExpiry ? 'Obrigatória (perecível)' : 'Opcional'} />
          <Input label="Nº Lote" placeholder="Gerado se vazio" value={batch} onChange={(e) => setBatch(e.target.value)} />
          <Input label="Nº Série" placeholder="Opcional" value={serial} onChange={(e) => setSerial(e.target.value)} />
        </div>
        <Input label="Descrição" value={desc} onChange={(e) => setDesc(e.target.value)} />
      </div>
    </Modal>
  );
}
