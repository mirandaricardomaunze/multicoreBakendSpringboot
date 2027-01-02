/**
 * Peças partilhadas pelos separadores de Vendas & Faturação — equivalentes web de
 * CommercialMetadataCoordinator (clientes, artigos, armazéns, negócios), ProductSearchComboBox/ProductLookupDialog,
 * BarcodeScanField, SensitivePrintCoordinator e dos diálogos de escolha de formato do desktop.
 */
import { useState, type ReactNode } from 'react';
import toast from 'react-hot-toast';
import { HiOutlineMagnifyingGlass, HiOutlinePlus, HiOutlineTrash, HiOutlineQrCode, HiOutlinePrinter } from 'react-icons/hi2';
import { Button, Input, RowCheckbox, Modal, Pager, Select, Spinner } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { comercialCoreApi } from '@/api/modules/comercialCore';
import { toNumOr0 as toNum } from '@/lib/number';
import { DISCOUNT_OUT_OF_RANGE, discountInput, isValidDiscount } from '@/lib/discount';
import { useIsManager, useUsername } from '@/hooks/useAccess';
import { fmtMoney, fmtNumber } from '@/lib/format';
import type { ClientDTO, ProductDTO, SensitiveDocumentType } from '@/contracts/generated';
import { addOrMergeLine, sumQty } from '@/components/domain/lines';

/* ───────────── Metadados (CommercialMetadataCoordinator) ───────────── */

export function useCommercialLookups() {
  const clients = useApi(['comercial', 'clients'], comercialCoreApi.getClients, { staleTime: 60_000 });
  const products = useApi(['comercial', 'products'], comercialCoreApi.getAllProducts, { staleTime: 60_000 });
  const warehouses = useApi(['comercial', 'warehouses'], comercialCoreApi.getWarehouses, { staleTime: 60_000 });
  // /api/business-units is a management area (ApiRolePolicy): a seller does not ask for it and just sees no business filter.
  const manager = useIsManager();
  const businessUnits = useApi(['comercial', 'business-units'], comercialCoreApi.getActiveBusinessUnits, { staleTime: 60_000, enabled: manager });
  return {
    clients: clients.data ?? [],
    products: products.data ?? [],
    warehouses: warehouses.data ?? [],
    businessUnits: businessUnits.data ?? [],
    loading: clients.isLoading || products.isLoading || warehouses.isLoading,
  };
}
export type CommercialLookups = ReturnType<typeof useCommercialLookups>;

export { useIsManager, useIsSeller, useUsername } from '@/hooks/useAccess';

/** Consumidor final: sem cliente (o desktop trata NUIT 000000000 ou nome "Consumidor Final" como sem registo). */
export function effectiveClientId(clients: ClientDTO[], id: number | null): number | null {
  if (id == null) return null;
  const c = clients.find((x) => x.id === id);
  if (!c) return null;
  if (c.taxId === '000000000' || (c.name ?? '').toLowerCase() === 'consumidor final') return null;
  return id;
}

export const clientOptions = (clients: ClientDTO[]) => [
  { value: '', label: 'Consumidor Final (sem registo)' },
  ...clients.map((c) => ({ value: String(c.id), label: `${c.name ?? ''}${c.taxId ? ` (${c.taxId})` : ''}` })),
];

export const blankToNull = (v: string | null | undefined) => (v && v.trim() ? v.trim() : null);
export { toNumOr0 as toNum } from '@/lib/number';

/* ───────────── Linhas de documento ───────────── */

/** IVA normal quando o artigo não tem taxa (ProductDTO.effectiveTaxRate / TaxRates.STANDARD_VAT). */
export const STANDARD_VAT = 0.16;
export const effectiveTaxRate = (p?: ProductDTO | null) => (p?.taxRate ?? STANDARD_VAT);
/** Preço de pré-visualização (CommercialOrderEditorActions.previewPrice): grosso a partir da qtd mínima. */
export function previewPrice(p: ProductDTO | undefined, qty: number): number {
  if (!p) return 0;
  if (p.wholesalePrice != null && p.wholesaleMinQty != null && qty >= p.wholesaleMinQty) return p.wholesalePrice;
  return p.unitPrice ?? 0;
}

export interface DraftLine {
  key: string;
  productId: number | null;
  quantity: string;
  discountPercentage: string;
  serialNumber: string;
  batchNumber: string | null;
  /** Preço fixado no documento (edição de encomenda existente); null = preço do catálogo. */
  fixedUnitPrice: number | null;
  taxRate: number | null;
}

let lineSeq = 0;
export const newLine = (p?: Partial<DraftLine>): DraftLine => ({
  key: `l${++lineSeq}`, productId: null, quantity: '1', discountPercentage: '0', serialNumber: '', batchNumber: null,
  fixedUnitPrice: null, taxRate: null, ...p,
});

export function lineFigures(line: DraftLine, products: ProductDTO[]) {
  const p = products.find((x) => x.id === line.productId);
  const qty = toNum(line.quantity);
  const price = line.fixedUnitPrice ?? previewPrice(p, qty);
  const disc = toNum(line.discountPercentage);
  const sub = price * qty * (1 - disc / 100);
  const rate = p ? effectiveTaxRate(p) : (line.taxRate ?? 0);
  const tax = sub * rate;
  const perPack = Math.max(1, p?.unitsPerPackage ?? 1);
  const perBox = Math.max(1, p?.packagesPerBox ?? 1) * perPack;
  const weight = (p?.grossUnitWeightKg ?? 0) * qty;
  return { product: p, qty, price, disc, sub, tax, total: sub + tax, rate, packages: qty / perPack, boxes: qty / perBox, weight };
}

export function draftTotals(lines: DraftLine[], products: ProductDTO[]) {
  return lines.reduce((acc, l) => {
    const f = lineFigures(l, products);
    return { sub: acc.sub + f.sub, tax: acc.tax + f.tax, total: acc.total + f.total, weight: acc.weight + f.weight };
  }, { sub: 0, tax: 0, total: 0, weight: 0 });
}

/** Valida como CommercialOrderSubmission.validateLines / buildInvoiceRequest. Devolve a mensagem de erro ou null. */
export function validateLines(lines: DraftLine[], products: ProductDTO[], what: string): string | null {
  if (lines.length === 0) return `Adicione pelo menos um item ${what}.`;
  for (let i = 0; i < lines.length; i++) {
    const l = lines[i];
    if (!products.some((p) => p.id === l.productId)) return `Seleccione o produto da linha ${i + 1}.`;
    if (toNum(l.quantity) <= 0) return `A quantidade da linha ${i + 1} deve ser positiva.`;
    const d = toNum(l.discountPercentage);
    if (!isValidDiscount(d)) return `Linha ${i + 1}: ${DISCOUNT_OUT_OF_RANGE}`;
  }
  return null;
}

/** Linhas → CreateInvoiceLineRequest (o desktop envia sem unitPrice: o servidor decide o preço). */
export const toInvoiceLines = (lines: DraftLine[], products: ProductDTO[]) => lines.map((l) => {
  const p = products.find((x) => x.id === l.productId);
  return {
    productId: l.productId,
    quantity: toNum(l.quantity),
    taxRate: p ? effectiveTaxRate(p) : (l.taxRate ?? 0),
    discountPercentage: toNum(l.discountPercentage),
    batchNumber: l.batchNumber,
    serialNumber: blankToNull(l.serialNumber),
  };
});

/** Grelha de itens com pesquisa de artigos e leitura de código de barras (ProductSearchComboBox + BarcodeScanField). */
export function LineItemsEditor({ lines, onChange, products, showSerial = true, showWeights = false, disabled, discountLocked = false, title = 'Itens' }: {
  lines: DraftLine[]; onChange: (l: DraftLine[]) => void; products: ProductDTO[]; showSerial?: boolean; showWeights?: boolean; disabled?: boolean;
  /** The discount is read-only (a seller's order: only a manager discounts it, decision 2027-01-01). */
  discountLocked?: boolean; title?: string;
}) {
  const [lookup, setLookup] = useState(false);
  const [barcode, setBarcode] = useState('');
  const [scanning, setScanning] = useState(false);
  const productOpts = products.map((p) => ({ value: String(p.id), label: `${p.sku ?? p.reference ?? ''} · ${p.name ?? ''}` }));
  const set = (key: string, patch: Partial<DraftLine>) => onChange(lines.map((l) => (l.key === key ? { ...l, ...patch } : l)));

  const addProducts = (selected: ProductDTO[]) => {
    let next = [...lines];
    for (const p of selected) {
      const blank = next.find((l) => l.productId == null);
      const known = next.some((l) => l.productId === p.id && l.fixedUnitPrice == null);
      if (blank && !known) { next = next.map((l) => (l === blank ? { ...l, productId: p.id ?? null, taxRate: effectiveTaxRate(p) } : l)); continue; }
      next = addOrMergeLine(next, newLine({ productId: p.id ?? null, taxRate: effectiveTaxRate(p) }), {
        same: (l) => l.productId === p.id && l.fixedUnitPrice == null, merge: (l) => ({ ...l, quantity: String(sumQty(l.quantity, 1)) }),
        name: p.name ?? undefined, qtyOf: (l) => toNum(l.quantity),
      });
    }
    onChange(next);
  };

  const scan = async () => {
    const code = barcode.trim();
    if (!code) return;
    const local = products.find((p) => p.barcode === code || p.sku === code || p.reference === code);
    if (local) { addProducts([local]); setBarcode(''); return; }
    setScanning(true);
    try {
      const p = await comercialCoreApi.findProductByBarcode(code);
      if (p?.id) addProducts([p]); else toast.error(`Código ${code} não encontrado.`);
      setBarcode('');
    } catch (e) {
      toast.error(errorText(e));
    } finally {
      setScanning(false);
    }
  };

  const totals = draftTotals(lines, products);
  const th = 'px-2 py-2 text-left font-semibold';
  return (
    <div className="card">
      <div className="flex flex-wrap items-center gap-2 border-b border-hairline p-3">
        <h3 className="mr-auto text-sm font-semibold">{title}</h3>
        {!disabled && <>
          <div className="flex items-center gap-1">
            <Input placeholder="Bipar código / SKU…" value={barcode} onChange={(e) => setBarcode(e.target.value)}
              onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); void scan(); } }} className="w-48" />
            <Button variant="outline" aria-label="Procurar código" title="Procurar código" icon={scanning ? <Spinner className="h-4 w-4" /> : <HiOutlineQrCode />} onClick={() => void scan()} />
          </div>
          <Button size="sm" variant="outline" icon={<HiOutlineMagnifyingGlass />} onClick={() => setLookup(true)}>Pesquisar artigos</Button>
          <Button size="sm" icon={<HiOutlinePlus />} onClick={() => onChange([...lines, newLine()])}>Adicionar linha</Button>
        </>}
      </div>
      <div className="overflow-x-auto">
        <table className="min-w-full text-sm">
          <thead className="bg-thead text-xs uppercase text-muted">
            <tr>
              <th className={th}>Produto</th><th className={th}>Qtd</th><th className={th}>Emb.</th><th className={th}>Cx.</th>
              {showWeights && <th className={th}>Peso kg</th>}
              <th className={th}>Preço Unit.</th><th className={th}>IVA</th><th className={th}>Desc. %</th>
              {showSerial && <th className={th}>Série</th>}
              <th className={`${th} text-right`}>Total</th><th />
            </tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {lines.length === 0 && (
              <tr><td colSpan={11} className="py-6 text-center text-xs text-muted">Sem itens. Pesquise artigos, bipe um código ou adicione uma linha.</td></tr>
            )}
            {lines.map((l) => {
              const f = lineFigures(l, products);
              return (
                <tr key={l.key}>
                  <td className="min-w-0 sm:min-w-[240px] px-2 py-1.5">
                    <Select value={l.productId ? String(l.productId) : ''} disabled={disabled} placeholder="Seleccionar produto…" options={productOpts}
                      onChange={(e) => {
                        const p = products.find((x) => String(x.id) === e.target.value);
                        // O artigo já está noutra linha: soma a quantidade lá e tira esta (nunca duas linhas do mesmo artigo).
                        const others = lines.filter((x) => x.key !== l.key);
                        if (p && others.some((x) => x.productId === p.id && x.fixedUnitPrice == null)) {
                          onChange(addOrMergeLine(others, l, { same: (x) => x.productId === p.id && x.fixedUnitPrice == null,
                            merge: (x) => ({ ...x, quantity: String(sumQty(x.quantity, l.quantity)) }), name: p.name ?? undefined, qtyOf: (x) => toNum(x.quantity) }));
                          return;
                        }
                        set(l.key, { productId: p?.id ?? null, taxRate: p ? effectiveTaxRate(p) : null, fixedUnitPrice: null });
                      }} />
                  </td>
                  <td className="min-w-[6rem] px-2 py-1.5"><Input type="number" min={0} step="any" disabled={disabled} value={l.quantity} onChange={(e) => set(l.key, { quantity: e.target.value })} /></td>
                  <td className="px-2 py-1.5 text-muted">{fmtNumber(f.packages)}</td>
                  <td className="px-2 py-1.5 text-muted">{fmtNumber(Math.round(f.boxes * 100) / 100)}</td>
                  {showWeights && <td className="px-2 py-1.5 text-muted">{fmtNumber(f.weight)}</td>}
                  <td className="whitespace-nowrap px-2 py-1.5">{fmtMoney(f.price)}</td>
                  <td className="px-2 py-1.5">{Math.round(f.rate * 100)}%</td>
                  <td className="min-w-[6rem] px-2 py-1.5"><Input type="number" min={0} max={100} step="any" disabled={disabled || discountLocked} title={discountLocked ? 'Só um Gestor dá desconto numa encomenda' : undefined} value={l.discountPercentage} onChange={(e) => set(l.key, { discountPercentage: discountInput(e.target.value) })} /></td>
                  {showSerial && <td className="min-w-[8rem] px-2 py-1.5"><Input disabled={disabled} value={l.serialNumber} onChange={(e) => set(l.key, { serialNumber: e.target.value })} /></td>}
                  <td className="whitespace-nowrap px-2 py-1.5 text-right font-medium">{fmtMoney(f.total)}</td>
                  <td className="px-2 py-1.5 text-right">
                    {!disabled && <Button size="xs" variant="ghost" icon={<HiOutlineTrash className="text-red-500" />} aria-label="Remover linha" onClick={() => onChange(lines.filter((x) => x.key !== l.key))} />}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-hairline px-4 py-3 text-sm">
        <span className="text-muted">{showWeights ? `Carga: ${fmtNumber(totals.weight)} kg` : `${lines.length} linha(s)`}</span>
        <span className="space-x-4">
          <span className="text-muted">Subtotal {fmtMoney(totals.sub)}</span>
          <span className="text-muted">IVA {fmtMoney(totals.tax)}</span>
          <span className="font-bold">Total Rascunho: {fmtMoney(totals.total)} (incl. IVA)</span>
        </span>
      </div>
      <ProductLookupModal open={lookup} onClose={() => setLookup(false)} onPick={(sel) => { addProducts(sel); setLookup(false); }} />
    </div>
  );
}

/** ProductLookupDialog.showMultiRemote — pesquisa paginada no servidor com selecção múltipla. */
export function ProductLookupModal({ open, onClose, onPick }: { open: boolean; onClose: () => void; onPick: (p: ProductDTO[]) => void }) {
  const [q, setQ] = useState('');
  const [term, setTerm] = useState('');
  const [page, setPage] = useState(0);
  const [picked, setPicked] = useState<Map<number, ProductDTO>>(new Map());
  const res = useApi(['comercial', 'products-page', term, page], () => comercialCoreApi.getProductsPage(term, null, page, 20), { enabled: open });
  const toggle = (p: ProductDTO) => {
    const m = new Map(picked);
    if (m.has(p.id!)) m.delete(p.id!); else m.set(p.id!, p);
    setPicked(m);
  };
  return (
    <Modal open={open} onClose={onClose} title="Pesquisar artigos" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button disabled={picked.size === 0} onClick={() => { onPick([...picked.values()]); setPicked(new Map()); }}>Adicionar {picked.size || ''}</Button></>}>
      <form className="mb-3 flex gap-2" onSubmit={(e) => { e.preventDefault(); setPage(0); setTerm(q); }}>
        <Input placeholder="Nome, SKU, referência ou código de barras…" value={q} onChange={(e) => setQ(e.target.value)} className="flex-1" autoFocus />
        <Button type="submit" variant="outline" icon={<HiOutlineMagnifyingGlass />}>Pesquisar</Button>
      </form>
      {res.isLoading ? <div className="py-8 text-center"><Spinner /></div> : (
        <div className="overflow-x-auto"><table className="min-w-full text-sm">
          <thead className="text-xs uppercase text-muted"><tr className="[&>th]:px-2 [&>th]:py-1.5"><th /><th className="text-left">SKU</th><th className="text-left">Produto</th><th className="text-left">Categoria</th><th className="text-right">Preço</th></tr></thead>
          <tbody className="divide-y divide-hairline">
            {(res.data?.items ?? []).map((p) => (
              <tr key={p.id} className="cursor-pointer hover:bg-slate-50 dark:hover:bg-slate-800/50 [&>td]:px-2" onClick={() => toggle(p)}>
                <td className="py-1.5"><RowCheckbox checked={picked.has(p.id!)} label={`Seleccionar ${p.name ?? ''}`} /></td>
                <td>{p.sku ?? p.reference}</td><td>{p.name}</td><td>{p.categoryName ?? '—'}</td><td className="whitespace-nowrap text-right tabular">{fmtMoney(p.unitPrice)}</td>
              </tr>
            ))}
            {(res.data?.items ?? []).length === 0 && <tr><td colSpan={5} className="py-6 text-center text-xs text-muted">Sem artigos.</td></tr>}
          </tbody>
        </table></div>
      )}
      {res.data && <Pager page={res.data.page} totalPages={res.data.totalPages} totalElements={res.data.totalElements} onChange={setPage} />}
    </Modal>
  );
}

/* ───────────── Impressão sensível (SensitivePrintCoordinator) ───────────── */

interface PendingReprint { type: SensitiveDocumentType; id: number; label: string; count: number; after?: () => void }

/**
 * Primeira via imprime directamente; vias seguintes exigem autorização presencial de outro gerente/administrador
 * (POST /api/print/{tipo}/{id}/reprint) — igual ao desktop.
 */
export function useSensitivePrint() {
  const [pending, setPending] = useState<PendingReprint | null>(null);
  const [busy, setBusy] = useState(false);

  const print = async (type: SensitiveDocumentType, id: number, label: string, firstPrint: () => Promise<Blob>, after?: () => void) => {
    try {
      const status = await comercialCoreApi.getPrintStatus(type, id);
      if (!status || !status.printCount) {
        await openBlob(firstPrint());
        after?.();
        return;
      }
      setPending({ type, id, label, count: status.printCount, after });
    } catch (e) {
      toast.error(errorText(e));
    }
  };

  const dialog = <ReprintDialog pending={pending} busy={busy} onClose={() => setPending(null)}
    onConfirm={async (approverUsername, approverPassword, reason) => {
      if (!pending) return;
      setBusy(true);
      try {
        await openBlob(comercialCoreApi.reprint(pending.type, pending.id, { approverUsername, approverPassword, reason, terminalName: 'POSTO-WEB' }));
        pending.after?.();
        setPending(null);
      } catch (e) {
        toast.error(errorText(e));
      } finally {
        setBusy(false);
      }
    }} />;
  return { print, dialog };
}

function ReprintDialog({ pending, busy, onClose, onConfirm }: {
  pending: PendingReprint | null; busy: boolean; onClose: () => void; onConfirm: (u: string, p: string, r: string) => void;
}) {
  const [u, setU] = useState('');
  const [p, setP] = useState('');
  const [r, setR] = useState('');
  const me = useUsername();
  const selfAuth = !!me && u.trim().toLowerCase() === me.toLowerCase();
  return (
    <Modal open={!!pending} onClose={onClose} title="Autorizar Reimpressão" size="sm"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button icon={<HiOutlinePrinter />} loading={busy} disabled={!u.trim() || !p || !r.trim() || selfAuth}
          onClick={() => onConfirm(u.trim(), p, r.trim())}>Autorizar e Reimprimir</Button></>}>
      <p className="mb-3 text-sm text-muted">A nova via ficará marcada e registada na auditoria.</p>
      <div className="form-flow">
        <Input label="Documento" value={pending?.label ?? ''} readOnly />
        <Input label="Vias já emitidas" value={String(pending?.count ?? 0)} readOnly />
        <Input label="Outro gerente/administrador" value={u} onChange={(e) => setU(e.target.value)}
          error={selfAuth ? 'Não pode autorizar a sua própria reimpressão.' : undefined} autoComplete="off" />
        <Input label="Senha" type="password" value={p} onChange={(e) => setP(e.target.value)} autoComplete="new-password" />
        <Input label="Motivo da reimpressão" value={r} onChange={(e) => setR(e.target.value)} />
      </div>
    </Modal>
  );
}

/* ───────────── Escolha de opção (ModernMessageDialog.choose) ───────────── */

export function ChoiceDialog({ open, title, message, options, onChoose, onClose }: {
  open: boolean; title: ReactNode; message?: ReactNode; options: string[]; onChoose: (index: number) => void; onClose: () => void;
}) {
  return (
    <Modal open={open} onClose={onClose} title={title} size="sm" footer={<Button variant="outline" onClick={onClose}>Cancelar</Button>}>
      {message && <p className="mb-4 whitespace-pre-line text-sm text-slate-600 dark:text-slate-300">{message}</p>}
      <div className="flex flex-col gap-2">
        {options.map((o, i) => <Button key={o} variant="outline" onClick={() => onChoose(i)}>{o}</Button>)}
      </div>
    </Modal>
  );
}

/** Abre um PDF e mostra o erro em toast. */
export async function openPdf(p: Promise<Blob>) {
  try {
    await openBlob(p);
  } catch (e) {
    toast.error(errorText(e));
  }
}


export const PAYMENT_METHODS = [
  { value: 'CASH', label: 'Numerário' }, { value: 'BANK_TRANSFER', label: 'Transferência' },
  { value: 'MPESA', label: 'M-Pesa' }, { value: 'CARD', label: 'Cartão' },
];
export const paymentMethodLabel = (c?: string | null) => PAYMENT_METHODS.find((m) => m.value === c?.toUpperCase())?.label ?? c ?? '—';

/** "Fatura FT-2026/7" — ou só "Fatura" quando o número ainda não foi atribuído (documento à espera de aprovação). */
export const docRef = (kind: string, number?: string | null) => (number ? `${kind} ${number}` : kind);

/**
 * What to tell the user when the invoice just created waits for an approver (a discount above 10%, or a seller's total
 * above the company's automatic limit): it has no number yet and moves no stock. Null when it was issued at once.
 */
export function pendingInvoiceMessage(invoice: { status?: string | null; totalAmount?: number | null }): string | null {
  const after = `Só recebe número e sai do stock depois de aprovada (${fmtMoney(invoice.totalAmount)}).`;
  if (invoice.status === 'PENDING_DISCOUNT_APPROVAL') return `Fatura com desconto superior a 10%: aguarda a aprovação de um Gestor. ${after}`;
  if (invoice.status === 'PENDING_APPROVAL') return `Fatura acima do limite de aprovação automática: aguarda aprovação. ${after}`;
  return null;
}
