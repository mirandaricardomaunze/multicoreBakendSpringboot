/** Faturas de Compra (V/FT) — ComprasPanel.createComprasTab, PurchaseInvoiceOperations, SupplierReturnDialog, SupplierRefundDialog. */
import { purchaseDetails } from '@/components/domain/documentDetails';
import { useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineArrowDownTray, HiOutlineArrowUturnLeft, HiOutlineBanknotes, HiOutlinePlus, HiOutlineTrash } from 'react-icons/hi2';
import { Button, DataTable, Input, Modal, Select, type Column } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { purchasesApi } from '@/api/modules/purchases';
import type { CreatePurchaseLineRequest, CreatePurchaseRequest, PurchaseDTO, PurchasesCreateSupplierReturnRequestLine } from '@/contracts/generated';
import { fmtDateTime, fmtMoney, fmtNumber } from '@/lib/format';
import { PackageQuantityInput, ProductPicker, WarehouseSelect, round2, toNum, useCompanyId, useProducts, useWarehouses } from '@/components/domain/inventory';
import { addOrMergeLine } from '@/components/domain/lines';
import {
  CurrencyField, EMPTY_INVOICE, SupplierInvoiceInputs, percentToRate, rateLabel, useBaseCurrency, useDefaultCurrency,
  useSuppliers, useTreasuryAccounts, type InvoiceValue,
} from './shared';

const supplierOwes = (p: PurchaseDTO) => {
  const kept = (p.totalAmount ?? 0) - (p.returnedAmount ?? 0);
  const owed = (p.amountPaid ?? 0) - kept;
  return owed > 0 ? round2(owed) : 0;
};

export default function InvoicesTab() {
  const companyId = useCompanyId();
  const purchases = useApi(['purchases', 'invoices'], () => purchasesApi.getPurchasesByCompany(companyId), { enabled: companyId > 0 });
  const warehouses = useWarehouses();
  const [bu, setBu] = useState('');
  const [creating, setCreating] = useState(false);
  const [returning, setReturning] = useState<PurchaseDTO | null>(null);
  const [refunding, setRefunding] = useState<PurchaseDTO | null>(null);

  const whName = (id?: number | null) => (id == null ? '—' : warehouses.data?.find((w) => w.id === id)?.name ?? `#${id}`);
  const buNames = useMemo(() => [...new Set((purchases.data ?? []).map((p) => p.businessUnitName).filter((x): x is string => !!x))].sort(), [purchases.data]);
  const rows = useMemo(() => (purchases.data ?? []).filter((p) => !bu || (bu === '—' ? !p.businessUnitName : p.businessUnitName === bu)), [purchases.data, bu]);

  const columns: Column<PurchaseDTO>[] = [
    { key: 'purchaseNumber', header: 'Nº Documento' },
    { key: 'supplierName', header: 'Fornecedor' },
    { key: 'warehouse', header: 'Armazém', value: (p) => whName(p.warehouseId) },
    { key: 'supplierInvoiceNumber', header: 'Fatura Forn.' },
    { key: 'totalAmount', header: 'Total Faturado', align: 'right', render: (p) => fmtMoney(p.totalAmount, p.currency ?? 'MT') },
    { key: 'taxAmount', header: 'Imposto', wideOnly: true, align: 'right', render: (p) => fmtMoney(p.taxAmount, p.currency ?? 'MT') },
    { key: 'purchaseDate', header: 'Data', render: (p) => fmtDateTime(p.purchaseDate) },
    { key: 'businessUnitName', header: 'Negócio', wideOnly: true, value: (p) => p.businessUnitName ?? '—' },
    {
      key: 'actions', header: '', align: 'right', sortable: false, render: (p) => (
        <div className="flex justify-end gap-1">
          <Button size="xs" variant="outline" icon={<HiOutlineArrowUturnLeft />} onClick={() => setReturning(p)}>Devolver</Button>
          <Button size="xs" variant="ghost" icon={<HiOutlineBanknotes />} onClick={() => {
            if (supplierOwes(p) <= 0) toast.error('O fornecedor não deve nada nesta compra. Só há reembolso depois de devolver mercadoria já paga.');
            else setRefunding(p);
          }}>Reembolso</Button>
        </div>
      ),
    },
  ];

  return (
    <>
      <DataTable details={purchaseDetails} columns={columns} rows={rows} loading={purchases.isLoading} searchPlaceholder="Nº doc, fornecedor ou armazém…"
        toolbar={<>
          <Select value={bu} onChange={(e) => setBu(e.target.value)} placeholder="Todos os negócios" options={[{ value: '—', label: '—' }, ...buNames.map((b) => ({ value: b, label: b }))]} />
          <Button variant="success" icon={<HiOutlineArrowDownTray />} onClick={() => setCreating(true)}>Registar Compra</Button>
        </>} />
      {creating && <PurchaseFormModal onClose={() => setCreating(false)} />}
      {returning && <SupplierReturnModal purchase={returning} onClose={() => setReturning(null)} />}
      {refunding && <SupplierRefundModal purchase={refunding} onClose={() => setRefunding(null)} />}
    </>
  );
}

interface DraftLine extends CreatePurchaseLineRequest { productName: string }

function PurchaseFormModal({ onClose }: { onClose: () => void }) {
  const companyId = useCompanyId();
  const suppliers = useSuppliers();
  const warehouses = useWarehouses();
  const accounts = useTreasuryAccounts();
  const products = useProducts();
  const base = useBaseCurrency();
  const [currency, setCurrency] = useDefaultCurrency(base);
  const [supplierId, setSupplierId] = useState<number | null>(null);
  const [warehouseId, setWarehouseId] = useState<number | null>(null);
  const [accountId, setAccountId] = useState('');
  const [invoice, setInvoice] = useState<InvoiceValue>(EMPTY_INVOICE);
  const [lines, setLines] = useState<DraftLine[]>([]);
  const [productId, setProductId] = useState<number | null>(null);
  const [qty, setQty] = useState('');
  const [price, setPrice] = useState('');
  const [vat, setVat] = useState('');
  const [batch, setBatch] = useState('');
  const [serial, setSerial] = useState('');
  const [expiry, setExpiry] = useState('');
  const activeSuppliers = (suppliers.data ?? []).filter((s) => s.active);
  const product = products.data?.find((p) => p.id === productId) ?? null;

  const pickProduct = (id: number | null) => {
    setProductId(id);
    const p = products.data?.find((x) => x.id === id);
    // Proposes the article's saved purchase price; without one the field stays empty (a guessed cost would be recorded as real).
    if (p) setPrice(p.purchasePrice != null && p.purchasePrice > 0 ? String(round2(p.purchasePrice)) : '');
  };

  const addLine = () => {
    if (!product) { toast.error('Pesquise e seleccione um produto para adicionar.'); return; }
    const q = toNum(qty); const pr = toNum(price);
    if (q == null || q <= 0) { toast.error('A quantidade deve ser maior que zero.'); return; }
    if (pr == null || pr < 0) { toast.error('O preço não pode ser negativo.'); return; }
    if (product.tracksExpiry && !expiry) { toast.error(`'${product.name}' é perecível: indique a validade.`); return; }
    const tax = percentToRate(vat);
    if (tax === 'invalid') { toast.error('Indique a percentagem de IVA (ex.: 16) ou deixe o campo vazio.'); return; }
    const added = {
      productId: product.id, productName: product.name ?? '', quantity: q, unitPrice: pr,
      batchNumber: batch.trim() || null, serialNumber: serial.trim() || null, expirationDate: expiry || null, taxRate: tax,
    };
    // Mesmo artigo, lote, validade e série: soma à linha que já existe (com o preço e IVA agora indicados).
    setLines(addOrMergeLine(lines, added, {
      same: (l) => l.productId === added.productId && (l.batchNumber ?? null) === added.batchNumber && (l.expirationDate ?? null) === added.expirationDate && (l.serialNumber ?? null) === added.serialNumber,
      merge: (l) => ({ ...l, quantity: (l.quantity ?? 0) + q, unitPrice: pr, taxRate: tax }), name: product.name ?? undefined, qtyOf: (l) => l.quantity,
    }));
    setQty(''); setBatch(''); setSerial(''); setExpiry(''); setVat('');
  };
  const total = lines.reduce((s, l) => s + round2((l.unitPrice ?? 0) * (l.quantity ?? 0)), 0);

  const save = useAction((req: CreatePurchaseRequest) => purchasesApi.createPurchase(req), {
    success: (p) => `Compra ${p.purchaseNumber} registada · ${(p.amountPaid ?? 0) > 0 ? fmtMoney(p.totalAmount, p.currency ?? 'MT') : 'a crédito'}.`,
    invalidate: [['purchases']], onSuccess: onClose,
  });
  const submit = () => {
    if (!supplierId || !warehouseId) { toast.error('Seleccione fornecedor e armazém.'); return; }
    if (!lines.length) { toast.error('Nenhum produto adicionado à compra.'); return; }
    const foreign = currency.currency !== base;
    save.mutate({
      supplierId, warehouseId, companyId, financeAccountId: accountId ? Number(accountId) : null,
      lines: lines.map(({ productName: _n, ...l }) => l),
      currency: currency.currency, exchangeRate: foreign ? toNum(currency.rate) : null,
      supplierInvoiceNumber: invoice.number.trim() || null, supplierInvoiceDate: invoice.date || null, dueDate: invoice.dueDate || null,
    });
  };

  return (
    <Modal open onClose={onClose} title="Registar Compra (Entrada de Stock)" size="xl"
      footer={<><span className="mr-auto self-center text-sm font-semibold">Total Compra: {fmtMoney(total, currency.currency)} (excl. IVA)</span>
        <Button variant="outline" onClick={onClose}>Cancelar</Button><Button variant="success" loading={save.isPending} onClick={submit}>Registar Compra</Button></>}>
      <p className="mb-3 text-sm text-muted">Registe a fatura do fornecedor; os artigos entram no stock do armazém escolhido.</p>
      <div className="form-flow">
        <Select label="Fornecedor" required value={supplierId ?? ''} placeholder="— Seleccione —" onChange={(e) => setSupplierId(e.target.value ? Number(e.target.value) : null)}
          options={activeSuppliers.map((s) => ({ value: s.id!, label: s.name ?? '' }))} />
        <WarehouseSelect warehouses={warehouses.data ?? []} value={warehouseId} onChange={setWarehouseId} label="Armazém de Destino" required />
        <Select label="Conta de Pagamento" value={accountId} onChange={(e) => setAccountId(e.target.value)}
          options={[{ value: '', label: 'A crédito (pagar depois)' }, ...(accounts.data ?? []).map((a) => ({ value: a.id!, label: `${a.name} (${fmtMoney(a.balance)})` }))]} />
        <CurrencyField value={currency} onChange={setCurrency} base={base} />
        <div className="field-full"><SupplierInvoiceInputs value={invoice} onChange={setInvoice} /></div>
      </div>
      <div className="mt-4 space-y-3 rounded-xl border border-hairline p-3">
        <ProductPicker products={products.data ?? []} value={productId} onChange={(p) => pickProduct(p?.id ?? null)} />
        <PackageQuantityInput product={product} value={qty} onChange={setQty} />
        <div className="form-flow">
          <Input label="Preço Unit. Custo (moeda do doc.)" inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} />
          <Input label="IVA da fatura (%)" placeholder="Vazio = taxa do artigo" value={vat} onChange={(e) => setVat(e.target.value)} />
          <Input label="Nº Lote (opcional)" value={batch} onChange={(e) => setBatch(e.target.value)} />
          <Input label="Nº Série (opcional)" value={serial} onChange={(e) => setSerial(e.target.value)} />
          <Input label="Validade do lote" type="date" value={expiry} onChange={(e) => setExpiry(e.target.value)} hint={product?.tracksExpiry ? 'Obrigatória (perecível)' : 'Só para perecíveis'} />
        </div>
        <div className="flex justify-end"><Button icon={<HiOutlinePlus />} onClick={addLine}>Adicionar linha</Button></div>
      </div>
      <div className="mt-3">
        <DataTable search={false} dense rows={lines} rowKey={(_, i) => i} columns={[
          { key: 'productName', header: 'Produto' },
          { key: 'quantity', header: 'Qtd', align: 'right', render: (l) => fmtNumber(l.quantity) },
          { key: 'unitPrice', header: 'Preço Custo', align: 'right', render: (l) => fmtMoney(l.unitPrice, currency.currency) },
          { key: 'lot', header: 'Lote/Série', render: (l) => [l.batchNumber && `L: ${l.batchNumber}`, l.expirationDate && `V: ${l.expirationDate}`, l.serialNumber && `S: ${l.serialNumber}`].filter(Boolean).join(' ') || '—' },
          { key: 'sub', header: 'Subtotal', align: 'right', render: (l) => fmtMoney(round2((l.unitPrice ?? 0) * (l.quantity ?? 0)), currency.currency) },
          { key: 'tax', header: 'IVA', render: (l) => (l.taxRate == null ? `${rateLabel(products.data?.find((p) => p.id === l.productId)?.taxRate)} (artigo)` : rateLabel(l.taxRate)) },
          { key: 'x', header: '', sortable: false, align: 'right', render: (_l, i) => <Button size="xs" variant="ghost" icon={<HiOutlineTrash />} onClick={() => setLines(lines.filter((_, j) => j !== i))} /> },
        ]} />
      </div>
    </Modal>
  );
}

function SupplierReturnModal({ purchase, onClose }: { purchase: PurchaseDTO; onClose: () => void }) {
  const [qty, setQty] = useState<Record<number, string>>({});
  const [reason, setReason] = useState('');
  const lines = purchase.lines ?? [];
  const save = useAction(() => {
    const out: PurchasesCreateSupplierReturnRequestLine[] = [];
    for (const l of lines) {
      const q = toNum(qty[l.id!] ?? '') ?? 0;
      const available = (l.quantity ?? 0) - (l.returnedQuantity ?? 0);
      if (q < 0) throw new Error('A quantidade a devolver não pode ser negativa.');
      if (q > available) throw new Error(`${l.productName}: só pode devolver ${fmtNumber(available)}.`);
      if (q > 0) out.push({ purchaseLineId: l.id, quantity: q });
    }
    if (!out.length) throw new Error('Indique a quantidade a devolver em pelo menos uma linha.');
    if (!reason.trim()) throw new Error('Indique o motivo da devolução.');
    return purchasesApi.registerSupplierReturn(purchase.id!, { reason: reason.trim(), lines: out });
  }, {
    success: `Devolução da compra ${purchase.purchaseNumber} a ${purchase.supplierName} registada. A dívida e o stock foram actualizados.`,
    invalidate: [['purchases']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Devolver ao Fornecedor" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar Devolução</Button></>}>
      <p className="mb-3 text-sm text-muted">Compra {purchase.purchaseNumber} — {purchase.supplierName}. A mercadoria sai do armazém e a dívida ao fornecedor baixa.</p>
      <DataTable search={false} dense rows={lines} columns={[
        { key: 'productName', header: 'Artigo' },
        { key: 'quantity', header: 'Comprado', align: 'right', render: (l) => fmtNumber(l.quantity) },
        { key: 'returnedQuantity', header: 'Já devolvido', align: 'right', render: (l) => fmtNumber(l.returnedQuantity ?? 0) },
        { key: 'available', header: 'Pode devolver', align: 'right', render: (l) => fmtNumber((l.quantity ?? 0) - (l.returnedQuantity ?? 0)) },
        { key: 'toReturn', header: 'A devolver', sortable: false, render: (l) => <Input className="w-28" inputMode="decimal" value={qty[l.id!] ?? ''} onChange={(e) => setQty({ ...qty, [l.id!]: e.target.value })} /> },
      ]} />
      <div className="mt-3"><Input label="Motivo da devolução" required value={reason} onChange={(e) => setReason(e.target.value)} /></div>
    </Modal>
  );
}

function SupplierRefundModal({ purchase, onClose }: { purchase: PurchaseDTO; onClose: () => void }) {
  const accounts = useTreasuryAccounts();
  const owes = supplierOwes(purchase);
  const [accountId, setAccountId] = useState('');
  const [amount, setAmount] = useState(String(owes));
  const [reference, setReference] = useState('');
  const save = useAction(() => {
    const acc = Number(accountId || accounts.data?.[0]?.id);
    const v = toNum(amount);
    if (!acc) throw new Error('Registe uma conta de tesouraria primeiro.');
    if (v == null || v <= 0) throw new Error('Indique o valor recebido.');
    return purchasesApi.registerSupplierRefund(purchase.id!, v, acc, reference);
  }, {
    success: `Reembolso de ${fmtMoney(toNum(amount))} da compra ${purchase.purchaseNumber} de ${purchase.supplierName} registado.`,
    invalidate: [['purchases']], onSuccess: onClose,
  });
  return (
    <Modal open onClose={onClose} title="Reembolso do Fornecedor" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button><Button loading={save.isPending} onClick={() => save.mutate()}>Registar Reembolso</Button></>}>
      <p className="mb-3 text-sm text-muted">Compra {purchase.purchaseNumber} — {purchase.supplierName}: o fornecedor deve {fmtMoney(owes)}.</p>
      <div className="form-flow">
        <Select label="Conta onde entrou" value={accountId} onChange={(e) => setAccountId(e.target.value)} options={(accounts.data ?? []).map((a) => ({ value: a.id!, label: a.name ?? '' }))} />
        <Input label="Valor recebido (MT)" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <Input label="Referência (opcional)" value={reference} onChange={(e) => setReference(e.target.value)} />
      </div>
    </Modal>
  );
}
