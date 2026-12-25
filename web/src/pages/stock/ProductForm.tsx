/** Registar / Editar Produto — StockProductFormDialog + StockProductFormValidator + StockProductFormBuilder. */
import { useEffect, useState } from 'react';
import { Button, Checkbox, FormGrid, Input, Modal, Select } from '@/components/ui';
import { useAction, useApi } from '@/hooks/api';
import { stockProductsApi } from '@/api/modules/stockProducts';
import type { CreateProductRequest, ProductDTO, TaxRateDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { STANDARD_VAT, withVat } from '@/lib/vat';
import { OnlineShopPublishBox, useOnlineShopPublish } from '@/components/domain/OnlineShopPublishBox';
import { ProductPicker, readScaledImage, toNum, useProducts } from './components';

interface FormState {
  sku: string; reference: string; barcode: string; name: string; categoryId: string; taxRateId: string;
  salesPrice: string; purchasePrice: string; minStock: string; packagesPerBox: string; unitsPerPackage: string;
  netWeight: string; grossWeight: string; wholesalePrice: string; wholesaleMinQty: string; description: string;
  perishable: boolean; shelfLifeDays: string;
}
const EMPTY: FormState = {
  sku: '', reference: '', barcode: '', name: '', categoryId: '', taxRateId: '', salesPrice: '', purchasePrice: '', minStock: '0',
  packagesPerBox: '1', unitsPerPackage: '1', netWeight: '', grossWeight: '', wholesalePrice: '', wholesaleMinQty: '', description: '',
  perishable: false, shelfLifeDays: '0',
};
const s = (v: number | null | undefined) => (v == null ? '' : String(v));
function fromProduct(p: ProductDTO): FormState {
  return {
    sku: p.sku ?? '', reference: p.reference ?? '', barcode: p.barcode ?? '', name: p.name ?? '', categoryId: s(p.categoryId), taxRateId: s(p.taxRateId),
    salesPrice: s(p.unitPrice), purchasePrice: s(p.purchasePrice ?? 0), minStock: s(p.minStock ?? 0), packagesPerBox: s(p.packagesPerBox),
    unitsPerPackage: s(p.unitsPerPackage), netWeight: s(p.netUnitWeightKg), grossWeight: s(p.grossUnitWeightKg), wholesalePrice: s(p.wholesalePrice),
    wholesaleMinQty: s(p.wholesaleMinQty), description: p.description ?? '', perishable: p.tracksExpiry, shelfLifeDays: s(p.shelfLifeDays ?? 0),
  };
}
const positiveOrNull = (raw: string) => { const n = toNum(raw); return n != null && n > 0 ? n : null; };
const posInt = (raw: string, label: string) => {
  const n = Number.parseInt(raw.trim(), 10);
  if (!Number.isFinite(n) || n <= 0 || String(n) !== raw.trim()) throw new Error(`Indique ${label} como número inteiro maior que zero.`);
  return n;
};

/** mode create: novo artigo; edit: artigo (pré-)seleccionado com selector para trocar. */
export function ProductFormModal({ mode, productId, onClose, onCreated }: {
  mode: 'create' | 'edit'; productId?: number | null; onClose: () => void; onCreated?: (p: ProductDTO) => void;
}) {
  const products = useProducts();
  const categories = useApi(['stock', 'categories-active'], stockProductsApi.getActiveCategories);
  const vatRates = useApi(['stock', 'vat-rates'], stockProductsApi.getActiveVatRates);
  const [selectedId, setSelectedId] = useState<number | null>(productId ?? null);
  const selected = products.data?.find((p) => p.id === selectedId) ?? null;
  const shop = useOnlineShopPublish(mode === 'edit' ? selected?.id : null);
  const [f, setF] = useState<FormState>(EMPTY);
  const [image, setImage] = useState<Blob | null>(null);
  const [imageUrl, setImageUrl] = useState<string | null>(null);
  const [imageError, setImageError] = useState('');

  useEffect(() => { if (mode === 'edit' && selected) { setF(fromProduct(selected)); setImage(null); setImageUrl(null); } }, [mode, selected]);
  useEffect(() => {
    // StockProductFormBuilder.vatComboWithStandardSelected: no registo novo pré-selecciona a taxa IVA_STANDARD
    if (mode === 'create' && !f.taxRateId && vatRates.data) {
      const std = vatRates.data.find((r) => r.type === 'IVA_STANDARD');
      if (std) setF((cur) => ({ ...cur, taxRateId: String(std.id) }));
    }
  }, [mode, vatRates.data, f.taxRateId]);
  useEffect(() => () => { if (imageUrl) URL.revokeObjectURL(imageUrl); }, [imageUrl]);

  const pkgs = Number.parseInt(f.packagesPerBox, 10), units = Number.parseInt(f.unitsPerPackage, 10);
  const unitsPerBox = pkgs > 0 && units > 0 ? pkgs * units : null;
  const set = (k: keyof FormState) => (e: { target: { value: string } }) => setF({ ...f, [k]: e.target.value });

  const save = useAction(async () => {
    if (mode === 'edit' && !selected) throw new Error('Seleccione um produto válido.');
    const p = posInt(f.packagesPerBox, 'embalagens por caixa');
    const u = posInt(f.unitsPerPackage, 'unidades por embalagem');
    if ((mode === 'create' && !f.sku.trim()) || !f.name.trim() || !f.salesPrice.trim()) throw new Error('Preencha SKU, Nome e Preço de Venda.');
    const salesPrice = toNum(f.salesPrice), purchasePrice = f.purchasePrice.trim() ? toNum(f.purchasePrice) : 0, minStock = f.minStock.trim() ? toNum(f.minStock) : 0;
    if (salesPrice == null || purchasePrice == null || minStock == null) throw new Error('Preços e stock mínimo devem ser números válidos.');
    if (salesPrice < 0) throw new Error('O preço de venda não pode ser negativo.');
    if (purchasePrice < 0) throw new Error('O preço de compra não pode ser negativo.');
    if (minStock < 0) throw new Error('O stock mínimo não pode ser negativo.');
    const net = positiveOrNull(f.netWeight), gross = positiveOrNull(f.grossWeight);
    if (net != null && gross != null && gross < net) throw new Error('O peso bruto deve ser igual ou superior ao peso líquido.');
    const req: CreateProductRequest = {
      sku: mode === 'create' ? f.sku.trim() : null, reference: f.reference.trim() || null, barcode: f.barcode.trim() || null, name: f.name.trim(),
      unitPrice: salesPrice, purchasePrice, minStock, unitsPerBox: p * u, packagesPerBox: p, unitsPerPackage: u,
      categoryId: f.categoryId ? Number(f.categoryId) : null,
      saleType: mode === 'create' ? 'UNIT' : selected?.saleType ?? 'UNIT', stockTracked: mode === 'create' ? true : selected!.stockTracked,
      taxRateId: f.taxRateId ? Number(f.taxRateId) : null, description: f.description.trim() || null,
      wholesalePrice: positiveOrNull(f.wholesalePrice), wholesaleMinQty: positiveOrNull(f.wholesaleMinQty),
      netUnitWeightKg: net, grossUnitWeightKg: gross, businessUnitId: mode === 'create' ? null : selected?.businessUnitId ?? null,
      tracksExpiry: f.perishable, shelfLifeDays: Number.parseInt(f.shelfLifeDays, 10) || 0,
    };
    const saved = mode === 'create' ? await stockProductsApi.createProduct(req) : await stockProductsApi.updateProduct(selected!.id!, req);
    if (image) await stockProductsApi.updateProductImage(mode === 'create' ? saved.id! : selected!.id!, image);
    if (mode === 'edit') await shop.pendingSave(selected!.id!);
    return saved;
  }, {
    success: (p) => (mode === 'create' ? `Produto «${p.name}» registado.` : `Produto «${f.name.trim()}» actualizado.`),
    invalidate: [['stock'], ['inventory']],
    onSuccess: (p) => { onClose(); if (mode === 'create') onCreated?.(p); },
  });

  const pickImage = async (file?: File) => {
    if (!file) return;
    try {
      const blob = await readScaledImage(file);
      setImage(blob); setImageError('');
      if (imageUrl) URL.revokeObjectURL(imageUrl);
      setImageUrl(URL.createObjectURL(blob));
    } catch (e) { setImageError((e as Error).message); }
  };

  return (
    <Modal open onClose={onClose} title={mode === 'create' ? 'Registar Novo Produto' : 'Editar Produto'} size="lg"
      footer={<><Button variant="outline" onClick={onClose}>Cancelar</Button>
        <Button loading={save.isPending} onClick={() => save.mutate()}>{mode === 'create' ? 'Registar Produto' : 'Actualizar'}</Button></>}>
      {mode === 'edit' && <div className="mb-4"><ProductPicker products={products.data ?? []} value={selectedId} onChange={(p) => setSelectedId(p?.id ?? null)} label="Produto a Editar" /></div>}
      <FormGrid>
        <Input label={mode === 'create' ? 'SKU / Código (único)' : 'SKU (identificador único)'} required disabled={mode === 'edit'} value={f.sku} onChange={set('sku')} />
        <Input label="Referência" value={f.reference} onChange={set('reference')} />
        <Input label="Código de Barras" value={f.barcode} onChange={set('barcode')} />
        <Input label="Nome do Produto" required value={f.name} onChange={set('name')} containerClassName="field-full" />
        <Select label="Categoria" value={f.categoryId} onChange={set('categoryId')}
          options={[{ value: '', label: 'Sem categoria' }, ...(categories.data ?? []).map((c) => ({ value: c.id!, label: `${c.name}  (${c.code})` }))]} />
        <Select label="Taxa de IVA" value={f.taxRateId} onChange={set('taxRateId')}
          options={[{ value: '', label: 'IVA Padrão (16%)' }, ...(vatRates.data ?? []).map((r) => ({ value: r.id!, label: r.name ?? '' }))]} />
        <Input label="Stock Mínimo (unidades)" inputMode="decimal" value={f.minStock} onChange={set('minStock')} />
        <Input label="Preço de Venda sem IVA (MT, por caixa)" required inputMode="decimal" value={f.salesPrice} onChange={set('salesPrice')}
          hint={withVatHint(f.salesPrice, f.taxRateId, vatRates.data)} />
        <Input label="Preço de Compra (MT)" inputMode="decimal" value={f.purchasePrice} onChange={set('purchasePrice')} />
        <div />
        <Input label="Embalagens por Caixa" required inputMode="numeric" value={f.packagesPerBox} onChange={set('packagesPerBox')} />
        <Input label="Unidades por Embalagem" required inputMode="numeric" value={f.unitsPerPackage} onChange={set('unitsPerPackage')} />
        <Input label="Total de Unidades por Caixa" disabled value={unitsPerBox == null ? '—' : String(unitsPerBox)} />
        <Input label="Peso líquido/unidade (kg)" inputMode="decimal" value={f.netWeight} onChange={set('netWeight')} />
        <Input label="Peso bruto/unidade (kg)" inputMode="decimal" value={f.grossWeight} onChange={set('grossWeight')} />
        <div />
        <Input label="Preço Grosso (MT)" placeholder="Opcional - preço ao grosso" inputMode="decimal" value={f.wholesalePrice} onChange={set('wholesalePrice')} />
        <Input label="Qtd mín. grosso" placeholder="Qtd (unidades) a partir da qual aplica" inputMode="decimal" value={f.wholesaleMinQty} onChange={set('wholesaleMinQty')} />
        <div />
      </FormGrid>
      <div className="mt-3 flex flex-wrap items-end gap-4">
        <Checkbox label="Produto perecível (exige validade nas entradas)" checked={f.perishable} onChange={(v) => setF({ ...f, perishable: v })} />
        <Input label="Prazo (dias)" inputMode="numeric" className="w-28" value={f.shelfLifeDays} onChange={set('shelfLifeDays')} hint="0 = sem prazo" />
      </div>
      <div className="mt-3"><Input label="Descrição" value={f.description} onChange={set('description')} /></div>
      <div className="mt-3 flex items-center gap-4">
        <div className="flex h-24 w-24 items-center justify-center overflow-hidden rounded-lg border border-hairline text-xs text-muted">
          {imageUrl ? <img src={imageUrl} alt="" className="h-full w-full object-contain" />
            : selected?.image && mode === 'edit' ? <img src={selected.image.startsWith('data:') || selected.image.startsWith('http') ? selected.image : `data:image/png;base64,${selected.image}`} alt="" className="h-full w-full object-contain" />
              : 'Sem imagem'}
        </div>
        <Input label={mode === 'create' ? 'Imagem (opcional)' : 'Nova Imagem (opcional)'} type="file" accept="image/png,image/jpeg" error={imageError || undefined}
          onChange={(e) => pickImage(e.target.files?.[0])} />
        <OnlineShopPublishBox state={shop} />
      </div>
    </Modal>
  );
}

/** What the customer pays for the price typed: the stored price excludes IVA (test report 2026-12-25). */
function withVatHint(price: string, taxRateId: string, rates?: TaxRateDTO[] | null): string | undefined {
  const value = toNum(price) ?? 0;
  if (value <= 0) return undefined;
  const picked = rates?.find((r) => String(r.id) === taxRateId);
  const rate = picked?.rate != null ? Number(picked.rate) : STANDARD_VAT;
  return rate === 0 ? 'Isento de IVA: o cliente paga este valor.' : `Com IVA (${+(rate * 100).toFixed(2)}%): ${fmtMoney(withVat(value, rate))}`;
}
