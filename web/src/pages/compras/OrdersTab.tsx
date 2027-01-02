/** Encomendas a Fornecedor (EC-F) — PurchaseOrdersPanel, PurchaseOrderOperationsCoordinator, PurchaseOrderReceivingDialog. */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineBarsArrowDown, HiOutlineClipboardDocumentCheck, HiOutlineNoSymbol, HiOutlinePencil, HiOutlinePlus, HiOutlineTag, HiOutlineTrash, HiOutlineTruck } from 'react-icons/hi2';
import { Button, ConfirmDialog, DataTable, Input, Modal, ReasonDialog, Select, StatusBadge, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { purchasesApi } from '@/api/modules/purchases';
import type { CreatePurchaseOrderLineRequest, ProductDTO, PurchaseOrderDTO, PurchaseOrderLineDTO, PurchasesReceivePurchaseOrderRequestReceiveLine } from '@/contracts/generated';
import { fmtDate, fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import { LabelsDialog, PackageQuantityInput, ProductPicker, WarehouseSelect, round2, toNum, useCompanyId, useIsManager, useProducts, useWarehouses, uuid } from '@/components/domain/inventory';
import { PackagingCountCell, compositionText } from '@/components/domain/packaging';
import { compositionOf } from '@/lib/packaging';
import { CurrencyField, EMPTY_INVOICE, SupplierInvoiceInputs, useBaseCurrency, useSuppliers, type CurrencyValue, type InvoiceValue } from './shared';
import { purchaseOrderDetails } from '@/components/domain/documentDetails';
import { addOrMergeLine, sumQty } from '@/components/domain/lines';

export interface OrderPrefill { supplierId?: number | null; productId?: number | null; quantity?: number | null; unitPrice?: number | null }

const OPEN = (s?: string | null) => s === 'ORDERED' || s === 'PARTIALLY_RECEIVED';
const outstanding = (l: PurchaseOrderLineDTO) => (l.quantity ?? 0) - (l.receivedQuantity ?? 0);

export default function OrdersTab({ prefill, onPrefillUsed }: { prefill: OrderPrefill | null; onPrefillUsed: () => void }) {
  const companyId = useCompanyId();
  const orders = useApi(['purchases', 'orders'], () => purchasesApi.findOrdersByCompany(companyId), { enabled: companyId > 0 });
  const products = useProducts();
  const [status, setStatus] = useState('');
  const [bu, setBu] = useState('');
  const [editor, setEditor] = useState<{ order: PurchaseOrderDTO | null; prefill: OrderPrefill | null } | null>(null);
  const [receiveAll, setReceiveAll] = useState<PurchaseOrderDTO | null>(null);
  const [receivePartial, setReceivePartial] = useState<PurchaseOrderDTO | null>(null);
  const [cancel, setCancel] = useState<PurchaseOrderDTO | null>(null);
  const [labels, setLabels] = useState<ProductDTO[] | null>(null);

  useEffect(() => {
    if (prefill) { setEditor({ order: null, prefill }); onPrefillUsed(); }
  }, [prefill, onPrefillUsed]);

  const doReceive = useAction((o: PurchaseOrderDTO) => purchasesApi.receiveOrder(o.id!), {
    success: 'Encomenda recebida · stock e dívida ao fornecedor actualizados.', invalidate: [['purchases']], onSuccess: () => setReceiveAll(null),
  });
  const doCancel = useAction(({ o, reason }: { o: PurchaseOrderDTO; reason: string }) => purchasesApi.cancelOrder(o.id!, reason), {
    success: 'Encomenda cancelada.', invalidate: [['purchases', 'orders']], onSuccess: () => setCancel(null),
  });

  const printLabels = (o: PurchaseOrderDTO) => {
    const ids = new Set((o.lines ?? []).filter((l) => (l.receivedQuantity ?? 0) > 0).map((l) => l.productId));
    const list = (products.data ?? []).filter((p) => ids.has(p.id));
    if (!list.length) { toast.error('Esta encomenda ainda não possui quantidades recebidas para emissão de etiquetas.'); return; }
    setLabels(list);
  };

  const buNames = useMemo(() => [...new Set((orders.data ?? []).map((o) => o.businessUnitName).filter((x): x is string => !!x))].sort(), [orders.data]);
  const rows = useMemo(() => (orders.data ?? []).filter((o) => (!status || o.status === status) && (!bu || (bu === '—' ? !o.businessUnitName : o.businessUnitName === bu))), [orders.data, status, bu]);

  const columns: Column<PurchaseOrderDTO>[] = [
    { key: 'orderNumber', header: 'Nº' },
    { key: 'supplierName', header: 'Fornecedor' },
    { key: 'status', header: 'Estado', render: (o) => <StatusBadge status={o.status} /> },
    { key: 'totalAmount', header: 'Total', align: 'right', render: (o) => fmtMoney(o.totalAmount, o.currency ?? 'MT') },
    { key: 'orderDate', header: 'Data', render: (o) => fmtDateTime(o.orderDate) },
    { key: 'expectedDate', header: 'Entrega prev.', render: (o) => fmtDate(o.expectedDate) },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (o) => o.businessUnitName ?? '—' },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (o) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlinePencil />} onClick={() => setEditor({ order: o, prefill: null })}>{OPEN(o.status) ? 'Editar' : 'Consultar'}</Button>
          {OPEN(o.status) && <>
            <Button size="xs" variant="success" icon={<HiOutlineTruck />} onClick={() => setReceiveAll(o)}>Receber</Button>
            <Button size="xs" variant="outline" icon={<HiOutlineBarsArrowDown />} onClick={() => setReceivePartial(o)}>Parcial</Button>
          </>}
          <Button size="xs" variant="ghost" icon={<HiOutlineTag />} onClick={() => printLabels(o)} title="Imprimir etiquetas" />
          {o.status !== 'CANCELLED' && o.status !== 'RECEIVED' && <Button size="xs" variant="ghost" icon={<HiOutlineNoSymbol />} onClick={() => setCancel(o)} title="Cancelar encomenda" />}
        </div>
      ),
    },
  ];

  return (
    <>
      <DataTable details={purchaseOrderDetails} columns={columns} rows={rows} loading={orders.isLoading} searchPlaceholder="Nº ou fornecedor…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={[{ value: '—', label: '—' }, ...buNames.map((b) => ({ value: b, label: b }))]} />
          <Select value={status} onChange={(e) => setStatus(e.target.value)} placeholder="Todos os estados"
            options={[{ value: 'ORDERED', label: 'Encomendado' }, { value: 'PARTIALLY_RECEIVED', label: 'Parcialmente recebido' }, { value: 'RECEIVED', label: 'Recebido' }, { value: 'CANCELLED', label: 'Cancelado' }]} />
          <Button variant="success" icon={<HiOutlineClipboardDocumentCheck />} onClick={() => setEditor({ order: null, prefill: null })}>Nova Encomenda</Button>
        </>} />

      {editor && <OrderEditor order={editor.order} prefill={editor.prefill} onClose={() => setEditor(null)} />}
      {receivePartial && <ReceivingModal order={receivePartial} onClose={() => setReceivePartial(null)} onLabels={setLabels} />}
      <ConfirmDialog open={!!receiveAll} onClose={() => setReceiveAll(null)} tone="success" confirmLabel="Receber encomenda" title="Confirmar recepção"
        loading={doReceive.isPending} onConfirm={() => receiveAll && doReceive.mutate(receiveAll)}
        message={`Receber a encomenda ${receiveAll?.orderNumber}? O stock do armazém será actualizado e a dívida ao fornecedor fica registada.`} />
      <ReasonDialog open={!!cancel} onClose={() => setCancel(null)} title={`Cancelar Encomenda ${cancel?.orderNumber ?? ''}`} label="Motivo do cancelamento"
        confirmLabel="Cancelar encomenda" loading={doCancel.isPending} onConfirm={(reason) => cancel && doCancel.mutate({ o: cancel, reason })} />
      <LabelsDialog open={!!labels} onClose={() => setLabels(null)} products={labels ?? []} />
    </>
  );
}

interface EditLine { productId: number | null; quantity: string; unitPrice: string; batchNumber: string; expirationDate: string; serialNumber: string; taxRate?: number | null }

function OrderEditor({ order, prefill, onClose }: { order: PurchaseOrderDTO | null; prefill: OrderPrefill | null; onClose: () => void }) {
  const companyId = useCompanyId();
  const manager = useIsManager();
  const suppliers = useSuppliers();
  const warehouses = useWarehouses();
  const products = useProducts();
  const base = useBaseCurrency();
  const anyReceived = (order?.lines ?? []).some((l) => (l.receivedQuantity ?? 0) > 0);
  const editable = !order || (OPEN(order.status) && (!anyReceived || manager));
  const [supplierId, setSupplierId] = useState<number | null>(order?.supplierId ?? prefill?.supplierId ?? null);
  const [warehouseId, setWarehouseId] = useState<number | null>(order?.warehouseId ?? null);
  const [expected, setExpected] = useState(order?.expectedDate?.slice(0, 10) ?? '');
  const [currency, setCurrency] = useState<CurrencyValue>({ currency: order?.currency ?? base, rate: order?.exchangeRate != null ? String(order.exchangeRate) : '' });
  const [lines, setLines] = useState<EditLine[]>(() => order?.lines?.map((l) => ({
    productId: l.productId ?? null, quantity: String(l.quantity ?? ''), unitPrice: String(l.unitPrice ?? ''), batchNumber: l.batchNumber ?? '',
    expirationDate: l.expirationDate ?? '', serialNumber: l.serialNumber ?? '', taxRate: l.taxRate,
  })) ?? (prefill?.productId ? [{ productId: prefill.productId, quantity: prefill.quantity ? String(prefill.quantity) : '', unitPrice: prefill.unitPrice != null ? String(prefill.unitPrice) : '0', batchNumber: '', expirationDate: '', serialNumber: '' }] : []));
  const [productId, setProductId] = useState<number | null>(null);
  const [qty, setQty] = useState('');
  const [price, setPrice] = useState('0');
  useEffect(() => { if (!order && !prefill?.supplierId) setCurrency((c) => (c.currency === 'MZN' ? { currency: base, rate: '' } : c)); }, [base, order, prefill]);
  useEffect(() => { if (!warehouseId && warehouses.data?.length) setWarehouseId(warehouses.data[0].id ?? null); }, [warehouses.data, warehouseId]);

  const product = products.data?.find((p) => p.id === productId) ?? null;
  const total = lines.reduce((s, l) => s + (toNum(l.quantity) ?? 0) * (toNum(l.unitPrice) ?? 0), 0);
  const setLine = (i: number, patch: Partial<EditLine>) => setLines(lines.map((l, j) => (j === i ? { ...l, ...patch } : l)));

  const addLine = () => {
    if (!product) { toast.error('Seleccione um produto para adicionar.'); return; }
    const q = toNum(qty); const p = toNum(price);
    if (q == null || q <= 0 || p == null || p < 0) { toast.error('Indique quantidade positiva e preço válido.'); return; }
    setLines(addOrMergeLine(lines, { productId: product.id!, quantity: String(q), unitPrice: String(p), batchNumber: '', expirationDate: '', serialNumber: '' }, {
      same: (l) => l.productId === product.id, merge: (l) => ({ ...l, quantity: String(sumQty(l.quantity, q)), unitPrice: String(p) }),
      name: product.name ?? undefined, qtyOf: (l) => toNum(l.quantity),
    }));
    setQty(''); setPrice('0');
  };

  const save = useAction(async () => {
    if (!supplierId || !warehouseId) throw new Error('Seleccione fornecedor e armazém.');
    if (!lines.length) throw new Error('Adicione pelo menos uma linha.');
    const out: CreatePurchaseOrderLineRequest[] = lines.map((l, i) => {
      const q = toNum(l.quantity); const p = toNum(l.unitPrice);
      if (!l.productId) throw new Error(`Seleccione o produto da linha ${i + 1}.`);
      if (q == null || q <= 0) throw new Error(`A quantidade da linha ${i + 1} deve ser positiva.`);
      if (p == null || p < 0) throw new Error(`O preço da linha ${i + 1} não pode ser negativo.`);
      return { productId: l.productId, quantity: q, unitPrice: p, batchNumber: l.batchNumber.trim() || null, expirationDate: l.expirationDate || null, serialNumber: l.serialNumber.trim() || null };
    });
    if (order) {
      return purchasesApi.updateOrder(order.id!, { version: order.version, supplierId, warehouseId, expectedDate: expected || null, notes: order.notes ?? null, lines: out });
    }
    const foreign = currency.currency !== base;
    return purchasesApi.createOrder({ supplierId, warehouseId, companyId, expectedDate: expected || null, notes: null, lines: out, currency: currency.currency, exchangeRate: foreign ? toNum(currency.rate) : null });
  }, { success: (o) => `Encomenda ${o.orderNumber} ${order ? 'actualizada' : 'criada'}.`, invalidate: [['purchases']], onSuccess: onClose });

  const title = !order ? 'Nova Encomenda a Fornecedor' : `${editable ? 'Editar' : 'Consultar'} Encomenda ${order.orderNumber}`;
  return (
    <Modal open onClose={onClose} title={title} size="full"
      footer={<><span className="mr-auto self-center text-sm font-semibold">Total da Encomenda: {fmtMoney(total, currency.currency)}</span>
        <Button variant="outline" onClick={onClose}>Fechar</Button>
        {editable && <Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>{order ? 'Guardar alterações' : 'Emitir Encomenda'}</Button>}</>}>
      {order && editable && anyReceived && (
        <p className="mb-3 rounded-lg bg-amber-50 p-2 text-sm text-amber-800 dark:bg-amber-900/30 dark:text-amber-200">
          Encomenda com recepção parcial: pode acrescentar artigos e mudar quantidades, mas não abaixo do já recebido; preço e IVA dos artigos já recebidos ficam fixos.
        </p>
      )}
      <div className="form-flow">
        <Select label="Fornecedor" required disabled={!editable} value={supplierId ?? ''} placeholder="— Seleccione —" onChange={(e) => setSupplierId(e.target.value ? Number(e.target.value) : null)}
          options={(suppliers.data ?? []).filter((s) => s.active || s.id === supplierId).map((s) => ({ value: s.id!, label: s.name ?? '' }))} />
        <WarehouseSelect warehouses={warehouses.data ?? []} value={warehouseId} onChange={setWarehouseId} label="Armazém de destino" required />
        <CurrencyField value={currency} onChange={setCurrency} base={base} disabled={!!order} />
        <Input label="Entrega prevista" type="date" disabled={!editable} value={expected} onChange={(e) => setExpected(e.target.value)} />
      </div>
      {editable && (
        <div className="form-flow mt-4 rounded-xl border border-hairline p-3">
          <ProductPicker products={products.data ?? []} value={productId} onChange={(p) => setProductId(p?.id ?? null)} label="Produto" />
          <PackageQuantityInput product={product} value={qty} onChange={setQty} label="Qtd" />
          <Input label="Preço unit. (compra)" inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} />
          <Button icon={<HiOutlinePlus />} onClick={addLine}>Adicionar</Button>
        </div>
      )}
      <div className="mt-3 overflow-x-auto">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr><th className="px-2 py-2 text-left">Produto</th><th className="px-2 text-right">Qtd (un)</th><th className="px-2 text-right">Recebido</th><th className="px-2 text-right">Preço Unit.</th>
              <th className="px-2 text-left">Lote</th><th className="px-2 text-left">Validade</th><th className="px-2 text-left">Série</th><th className="px-2 text-right">Total</th><th /></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {lines.map((l, i) => {
              const p = products.data?.find((x) => x.id === l.productId);
              const received = order?.lines?.[i]?.receivedQuantity ?? 0;
              return (
                <tr key={i}>
                  <td className="px-2 py-1">{p?.name ?? order?.lines?.[i]?.productName ?? `#${l.productId}`}</td>
                  <td className="px-2"><Input className="w-24 text-right" disabled={!editable} value={l.quantity} onChange={(e) => setLine(i, { quantity: e.target.value })} /></td>
                  <td className="px-2 text-right">{fmtNumber(received)}</td>
                  <td className="px-2"><Input className="w-28 text-right" disabled={!editable || received > 0} value={l.unitPrice} onChange={(e) => setLine(i, { unitPrice: e.target.value })} /></td>
                  <td className="px-2"><Input className="w-28" disabled={!editable} value={l.batchNumber} onChange={(e) => setLine(i, { batchNumber: e.target.value })} /></td>
                  <td className="px-2"><Input type="date" disabled={!editable} value={l.expirationDate} onChange={(e) => setLine(i, { expirationDate: e.target.value })} /></td>
                  <td className="px-2"><Input className="w-28" disabled={!editable} value={l.serialNumber} onChange={(e) => setLine(i, { serialNumber: e.target.value })} /></td>
                  <td className="px-2 text-right">{fmtMoney(round2((toNum(l.quantity) ?? 0) * (toNum(l.unitPrice) ?? 0)), currency.currency)}</td>
                  <td className="px-2 text-right">{editable && received <= 0 && <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setLines(lines.filter((_, j) => j !== i))} />}</td>
                </tr>
              );
            })}
            {!lines.length && <tr><td colSpan={9} className="py-6 text-center text-muted">Sem linhas.</td></tr>}
          </tbody>
        </table>
      </div>
    </Modal>
  );
}

interface RecvRow { good: string; damaged: string; missing: string; notes: string }

function ReceivingModal({ order, onClose, onLabels }: { order: PurchaseOrderDTO; onClose: () => void; onLabels: (p: ProductDTO[]) => void }) {
  const products = useProducts();
  const lines = order.lines ?? [];
  const [rows, setRows] = useState<RecvRow[]>(() => lines.map((l) => ({ good: String(Math.max(0, outstanding(l))), damaged: '0', missing: '0', notes: '' })));
  const [invoice, setInvoice] = useState<InvoiceValue>(EMPTY_INVOICE);
  const set = (i: number, patch: Partial<RecvRow>) => setRows(rows.map((r, j) => (j === i ? { ...r, ...patch } : r)));
  const pos = (s: string) => Math.max(0, toNum(s) ?? 0);
  const productOf = (id: number | null | undefined) => (products.data ?? []).find((p) => p.id === id);

  const save = useAction(() => {
    const out: PurchasesReceivePurchaseOrderRequestReceiveLine[] = [];
    lines.forEach((l, i) => {
      const g = pos(rows[i].good), d = pos(rows[i].damaged), m = pos(rows[i].missing);
      if (g + d + m > outstanding(l)) throw new Error(`Linha '${l.productName}': a soma conferida (${fmtNumber(g + d + m)}) não pode exceder o saldo pendente (${fmtNumber(outstanding(l))}).`);
      if (g > 0 || d > 0 || m > 0) out.push({ lineId: l.id, quantity: g, damagedQuantity: d, missingQuantity: m, notes: rows[i].notes.trim() || null });
    });
    if (!out.length) throw new Error('Indique pelo menos uma quantidade a receber, danificada ou em falta.');
    return purchasesApi.receivePartial(order.id!, {
      lines: out, idempotencyKey: `PURCHASE-RECV-${uuid()}`,
      supplierInvoiceNumber: invoice.number.trim() || null, supplierInvoiceDate: invoice.date || null, dueDate: invoice.dueDate || null,
    });
  }, { success: (o) => `Recepção registada · ${o.status === 'RECEIVED' ? 'Recebido' : 'Parcialmente recebido'}.`, invalidate: [['purchases']], onSuccess: onClose });

  const labels = () => {
    const ids = new Set(lines.filter((_, i) => pos(rows[i].good) > 0).map((l) => l.productId));
    const list = (products.data ?? []).filter((p) => ids.has(p.id));
    if (!list.length) { toast.error('Indique pelo menos uma quantidade a receber para imprimir etiquetas.'); return; }
    onLabels(list);
  };

  return (
    <Modal open onClose={onClose} title="Conferência de Recepção de Mercadorias" size="xl"
      footer={<><Button variant="outline" icon={<HiOutlineTag />} onClick={labels} className="mr-auto">Etiquetas</Button>
        <Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={save.isPending} onClick={() => save.mutate()}>Confirmar recepção</Button></>}>
      <p className="mb-3 text-sm text-muted">Indique as quantidades físicas conferidas na descarga para dar entrada no stock.</p>
      <div className="mb-3 grid gap-3 text-sm sm:grid-cols-3">
        <div><span className="text-muted">Nº Encomenda:</span> <b>{order.orderNumber ?? `#${order.id}`}</b></div>
        <div><span className="text-muted">Fornecedor:</span> <b>{order.supplierName ?? '—'}</b></div>
        <div><span className="text-muted">Entrega prevista:</span> <b>{fmtDate(order.expectedDate)}</b></div>
      </div>
      <SupplierInvoiceInputs value={invoice} onChange={setInvoice} />
      <div className="mt-3 overflow-x-auto">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr><th className="px-2 py-2 text-left">Produto</th><th className="px-2 text-right">Encomendado</th><th className="px-2 text-right">Já recebido</th><th className="px-2 text-right">Pendente</th>
              <th className="px-2">A receber (boas)</th><th className="px-2">Danificado</th><th className="px-2">Falta definitiva</th><th className="px-2">Notas / Divergência</th></tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {lines.map((l, i) => (
              <tr key={l.id ?? i}>
                <td className="min-w-[12rem] px-2 py-1">{l.productName}<div className="text-xs text-muted">{compositionText(compositionOf(productOf(l.productId)))}</div></td>
                <td className="px-2 text-right">{fmtNumber(l.quantity)}</td>
                <td className="px-2 text-right">{fmtNumber(l.receivedQuantity ?? 0)}</td>
                <td className="px-2 text-right">{fmtNumber(outstanding(l))}</td>
                <td className="px-2"><PackagingCountCell label="A receber (boas)" composition={compositionOf(productOf(l.productId))} value={rows[i].good} onChange={(good) => set(i, { good })} /></td>
                <td className="px-2"><PackagingCountCell label="Danificado" composition={compositionOf(productOf(l.productId))} value={rows[i].damaged} onChange={(damaged) => set(i, { damaged })} /></td>
                <td className="px-2"><PackagingCountCell label="Falta definitiva" composition={compositionOf(productOf(l.productId))} value={rows[i].missing} onChange={(missing) => set(i, { missing })} /></td>
                <td className="min-w-[11rem] px-2"><Input value={rows[i].notes} onChange={(e) => set(i, { notes: e.target.value })} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Modal>
  );
}
