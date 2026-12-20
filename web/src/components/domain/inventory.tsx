/**
 * Componentes de inventário partilhados por Stock, Compras e Armazéns
 * (equivalentes a ProductSearchComboBox, BatchDisplay, ShelfLabelsDialog e PackageQuantityEditor do desktop).
 */
import { useEffect, useMemo, useState } from 'react';
import toast from 'react-hot-toast';
import { Button, Input, Modal, Select } from '@/components/ui';
import { useApi } from '@/hooks/api';
import { errorText, openBlob } from '@/api/http';
import { stockProductsApi } from '@/api/modules/stockProducts';
import { warehousesApi } from '@/api/modules/warehouses';
import { inventoryApi } from '@/api/modules/inventory';
import type { ProductDTO, WarehouseDTO, WarehouseType, WasteReason } from '@/contracts/generated';

export { useCompanyId, useIsAdmin, useIsManager } from '@/hooks/useAccess';
export { round2, toNum, uuid } from '@/lib/number';
import { useCompanyId, useIsAdmin } from '@/hooks/useAccess';
import { toNum } from '@/lib/number';

/** BatchDisplay.number — esconde lotes gerados pelo sistema. */
export function batchNumber(raw: string | null | undefined): string {
  if (!raw || !raw.trim() || raw === '-') return '—';
  const u = raw.toUpperCase();
  return u.startsWith('AUTO-') || u.startsWith('LEGACY') ? '—' : raw;
}
/** BatchDisplay.expiry — validade real ou null (ano 9999 = sem validade). */
export function batchExpiry(raw: string | null | undefined): string | null {
  if (!raw) return null;
  return Number(raw.slice(0, 4)) >= 9999 ? null : raw.slice(0, 10);
}
export function daysUntil(date: string): number {
  const d = new Date(`${date.slice(0, 10)}T00:00:00`);
  const t = new Date(); t.setHours(0, 0, 0, 0);
  return Math.round((d.getTime() - t.getTime()) / 86400000);
}

export const WAREHOUSE_TYPE_LABELS: Record<WarehouseType, string> = {
  STORE: 'Loja', DEPOT: 'Depósito', CENTRAL: 'Armazém Central', TRANSIT: 'Trânsito',
};
export const WASTE_REASON_LABELS: Record<WasteReason, string> = {
  EXPIRED: 'Validade Expirada', DAMAGED: 'Avaria / Quebra Física', COLD_CHAIN_FAILURE: 'Falha de Refrigeração',
  INTERNAL_CONSUMPTION: 'Consumo Interno / Amostra', THEFT_OR_SHRINKAGE: 'Furto / Quebra Desconhecida', OTHER: 'Outro Motivo',
};
export const TRANSFER_STATUS_LABELS: Record<string, string> = {
  DRAFT: 'Rascunho', AWAITING_SEPARATION: 'Aguarda separação', IN_SEPARATION: 'Em separação', SEPARATED: 'Separado',
  PENDING_APPROVAL: 'Pendente de aprovação', APPROVED: 'Aprovado', IN_TRANSIT: 'Em trânsito', RECEIVED: 'Recebido',
  RECEIVED_WITH_DISCREPANCY: 'Recebido c/ divergência', REJECTED: 'Rejeitado', CANCELLED: 'Cancelado',
};

/* ───────────── dados de apoio ───────────── */

export function useProducts() {
  return useApi(['stock', 'products'], stockProductsApi.getAllProducts, { staleTime: 60_000 });
}
export function useWarehouses() {
  const companyId = useCompanyId();
  return useApi(['inventory', 'warehouses', 'active'], () => warehousesApi.getWarehousesByCompany(companyId), { enabled: companyId > 0, staleTime: 60_000 });
}

/* ───────────── selecção de artigo com pesquisa ───────────── */

export function productLabel(p: ProductDTO): string {
  return `${p.name ?? ''} · ${p.sku ?? ''}${p.barcode ? ` · ${p.barcode}` : ''}`;
}

export function ProductPicker({ products, value, onChange, label = 'Artigo / Produto', required, disabled }: {
  products: ProductDTO[]; value: number | null; onChange: (p: ProductDTO | null) => void; label?: string; required?: boolean; disabled?: boolean;
}) {
  const [q, setQ] = useState('');
  const filtered = useMemo(() => {
    const t = q.trim().toLowerCase();
    const list = t ? products.filter((p) => `${p.name} ${p.sku} ${p.reference ?? ''} ${p.barcode ?? ''}`.toLowerCase().includes(t)) : products;
    const top = list.slice(0, 300);
    if (value != null && !top.some((p) => p.id === value)) {
      const sel = products.find((p) => p.id === value);
      if (sel) top.unshift(sel);
    }
    return top;
  }, [products, q, value]);
  return (
    <div className="space-y-1">
      <span className="block text-xs font-medium text-slate-600 dark:text-slate-300">{label}{required && <span className="text-red-500"> *</span>}</span>
      <div className="flex gap-2">
        <Input aria-label={`Pesquisar ${label}`} placeholder="Pesquisar código, nome ou barras…" value={q} onChange={(e) => setQ(e.target.value)} containerClassName="w-2/5 min-w-0" className="w-full" disabled={disabled} />
        <Select aria-label={label} value={value ?? ''} disabled={disabled} placeholder="— Seleccione —" containerClassName="min-w-0 flex-1"
          onChange={(e) => onChange(products.find((p) => p.id === Number(e.target.value)) ?? null)}
          options={filtered.map((p) => ({ value: p.id!, label: productLabel(p) }))} />
      </div>
    </div>
  );
}

export function WarehouseSelect({ warehouses, value, onChange, label = 'Armazém', placeholder = '— Seleccione —', required }: {
  warehouses: WarehouseDTO[]; value: number | null; onChange: (id: number | null) => void; label?: string; placeholder?: string; required?: boolean;
}) {
  return (
    <Select label={label} required={required} value={value ?? ''} placeholder={placeholder}
      onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
      options={warehouses.map((w) => ({ value: w.id!, label: w.name ?? `#${w.id}` }))} />
  );
}

/** PackageQuantityEditor: caixas + embalagens + unidades → total em unidades. */
export function PackageQuantityInput({ product, value, onChange, label = 'Quantidade (unidades)' }: {
  product: ProductDTO | null | undefined; value: string; onChange: (units: string) => void; label?: string;
}) {
  const [boxes, setBoxes] = useState('');
  const [packs, setPacks] = useState('');
  const upp = Math.max(1, product?.unitsPerPackage ?? 1);
  const upb = Math.max(1, product?.unitsPerBox ?? 1);
  useEffect(() => { setBoxes(''); setPacks(''); }, [product?.id]);
  const apply = (b: string, p: string) => {
    const total = (toNum(b) ?? 0) * upb + (toNum(p) ?? 0) * upp;
    if (total > 0) onChange(String(total));
  };
  return (
    <div className="space-y-1">
      <div className="form-flow">
        <Input label="Caixas" inputMode="decimal" value={boxes} onChange={(e) => { setBoxes(e.target.value); apply(e.target.value, packs); }} disabled={upb <= 1} />
        <Input label="Embalagens" inputMode="decimal" value={packs} onChange={(e) => { setPacks(e.target.value); apply(boxes, e.target.value); }} disabled={upp <= 1} />
        <Input label={label} required inputMode="decimal" value={value} onChange={(e) => onChange(e.target.value)} />
      </div>
      {product && <p className="text-xs text-muted">{product.packagesPerBox} emb/cx × {product.unitsPerPackage} un/emb = {product.unitsPerBox} un/cx</p>}
    </div>
  );
}

/* ───────────── etiquetas (ShelfLabelsDialog → PDF do servidor) ───────────── */

export function LabelsDialog({ open, onClose, products, defaultBatch }: { open: boolean; onClose: () => void; products: ProductDTO[]; defaultBatch?: string }) {
  const companyId = useCompanyId();
  const [selected, setSelected] = useState<number[]>([]);
  const [copies, setCopies] = useState('1');
  const [lot, setLot] = useState('');
  const [expiry, setExpiry] = useState('');
  const [layout, setLayout] = useState('A4');
  const [busy, setBusy] = useState(false);
  const [q, setQ] = useState('');
  useEffect(() => {
    if (open) { setSelected(products.length <= 5 ? products.map((p) => p.id!) : []); setLot(defaultBatch ?? ''); setExpiry(''); setCopies('1'); setQ(''); }
  }, [open, products, defaultBatch]);
  const visible = useMemo(() => {
    const t = q.trim().toLowerCase();
    return (t ? products.filter((p) => productLabel(p).toLowerCase().includes(t)) : products).slice(0, 200);
  }, [products, q]);
  const print = async () => {
    if (!selected.length) { toast.error('Seleccione pelo menos um artigo.'); return; }
    setBusy(true);
    try { await openBlob(inventoryApi.renderProductLabels(companyId, selected, Math.max(1, Math.round(toNum(copies) ?? 1)), lot, expiry, layout)); }
    catch (e) { toast.error(errorText(e)); }
    finally { setBusy(false); }
  };
  return (
    <Modal open={open} onClose={onClose} title="Etiquetas de Prateleira" size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Fechar</Button><Button loading={busy} onClick={print}>Imprimir etiquetas</Button></>}>
      <div className="grid gap-4 md:grid-cols-2">
        <div className="space-y-2">
          <Input placeholder="Filtrar artigos…" value={q} onChange={(e) => setQ(e.target.value)} />
          <div className="max-h-72 overflow-y-auto rounded-lg border border-hairline p-2 text-sm">
            {visible.map((p) => (
              <label key={p.id} className="flex cursor-pointer items-center gap-2 py-1">
                <input type="checkbox" checked={selected.includes(p.id!)}
                  onChange={(e) => setSelected(e.target.checked ? [...selected, p.id!] : selected.filter((x) => x !== p.id))} />
                <span className="truncate">{p.name}</span><span className="ml-auto text-xs text-muted">{p.sku}</span>
              </label>
            ))}
          </div>
          <p className="text-xs text-muted">{selected.length} artigo(s) seleccionado(s)</p>
        </div>
        <div className="form-flow">
          <Select label="Formato" value={layout} onChange={(e) => setLayout(e.target.value)} options={[{ value: 'A4', label: 'Folha A4' }, { value: 'THERMAL', label: 'Impressora térmica' }]} />
          <Input label="Cópias por artigo" inputMode="numeric" value={copies} onChange={(e) => setCopies(e.target.value)} />
          <Input label="Lote / OP (opcional)" value={lot} onChange={(e) => setLot(e.target.value)} />
          <Input label="Validade (opcional)" type="date" value={expiry} onChange={(e) => setExpiry(e.target.value)} />
        </div>
      </div>
    </Modal>
  );
}

/** Lê uma imagem e reduz para no máximo 320 px (UIHelper.readScaledImage). */
export async function readScaledImage(file: File, max = 320): Promise<Blob> {
  const url = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const i = new Image(); i.onload = () => resolve(i); i.onerror = () => reject(new Error('Não foi possível ler a imagem seleccionada.')); i.src = url;
    });
    const scale = Math.min(1, max / Math.max(img.width, img.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(img.width * scale));
    canvas.height = Math.max(1, Math.round(img.height * scale));
    canvas.getContext('2d')!.drawImage(img, 0, 0, canvas.width, canvas.height);
    return await new Promise<Blob>((resolve, reject) => canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('Imagem inválida.'))), 'image/png'));
  } finally {
    URL.revokeObjectURL(url);
  }
}

/** StockLockCoordinator: estado do trancamento de stock; quantidades ocultas para não-administradores. */
export function useStockLock() {
  const companyId = useCompanyId();
  const admin = useIsAdmin();
  const q = useApi(['inventory', 'stock-lock'], () => inventoryApi.isStockCountLocked(companyId).catch(() => false), { enabled: companyId > 0 });
  const locked = q.data === true;
  return { locked, known: q.data !== undefined, hidden: !admin && (q.data === undefined || locked), admin };
}
export const MASK = '•••';
