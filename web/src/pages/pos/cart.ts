/** Carrinho do POS — equivalente a PosCartItem + LineCalculator + TaxRates do desktop. */
import type { ClientDTO, POSCheckoutLineRequest, ProductDTO } from '@/contracts/generated';
import { fmtMoney } from '@/lib/format';
import { effectiveTaxRate, withVat } from '@/lib/vat';

export { STANDARD_VAT, effectiveTaxRate } from '@/lib/vat';
export const WALK_IN_CLIENT = 'Consumidor Final';
export const WEIGHT_FROM_SCALE = 'SCALE';
export const WEIGHT_TYPED = 'MANUAL';

export interface CartItem {
  key: string;
  product: ProductDTO;
  qty: number;
  /** Desconto de linha em percentagem (é assim que o LineCalculator e o backend o lêem). */
  discount: number;
  batch: string | null;
  serial: string | null;
  note: string;
  /** Preço acordado (cotação) — enviado ao servidor. */
  customUnitPrice: number | null;
  /** Preço resolvido pelo servidor (tabela/grosso) — só para mostrar; nunca é enviado. */
  listUnitPrice: number | null;
  /** Peso vindo da balança (null quando não houve pesagem). */
  scaleWeight: number | null;
}

let seq = 0;
export function newCartItem(product: ProductDTO, qty: number, discount = 0, extra: Partial<CartItem> = {}): CartItem {
  return {
    key: `l${Date.now()}_${seq++}`, product, qty, discount, batch: null, serial: null, note: '-',
    customUnitPrice: null, listUnitPrice: null, scaleWeight: null, ...extra,
  };
}

const r2 = (v: number) => Math.round((v + Number.EPSILON) * 100) / 100;
const r4 = (v: number) => Math.round((v + Number.EPSILON) * 10000) / 10000;

export function effectiveUnitPrice(i: CartItem): number {
  if (i.customUnitPrice != null && i.customUnitPrice > 0) return i.customUnitPrice;
  if (i.listUnitPrice != null && i.listUnitPrice > 0) return i.listUnitPrice;
  return Number(i.product.unitPrice ?? 0);
}

/** subtotal = preço × qtd; desconto = subtotal × (pct/100); líquido; IVA = líquido × taxa; total arredondado a 2 casas. */
export function lineAmounts(i: CartItem) {
  const subtotal = effectiveUnitPrice(i) * i.qty;
  const discount = i.discount > 0 ? subtotal * r4(i.discount / 100) : 0;
  const net = subtotal - discount;
  const tax = net * effectiveTaxRate(i.product.taxRate);
  return { net, tax, total: r2(net + tax) };
}

/** Shelf price the customer pays: the stored price excludes IVA, the POS adds the product's rate on top. */
export function priceWithVat(p: ProductDTO): number {
  return withVat(Number(p.unitPrice ?? 0), p.taxRate);
}

export function cartTotals(items: CartItem[]) {
  let net = 0, tax = 0, total = 0, units = 0;
  for (const i of items) {
    const a = lineAmounts(i);
    net += a.net; tax += a.tax; total += a.total; units += i.qty;
  }
  return { net: r2(net), tax: r2(tax), total: r2(total), units };
}

export function ivaCellLabel(i: CartItem): string {
  const rate = effectiveTaxRate(i.product.taxRate);
  if (rate === 0) return 'Isento';
  return `${fmtMoney(lineAmounts(i).tax)} (${+(rate * 100).toFixed(2)}%)`;
}

export function weightSource(i: CartItem): string | null {
  if (i.product.saleType !== 'WEIGHT') return null;
  return i.scaleWeight != null && i.scaleWeight === i.qty ? WEIGHT_FROM_SCALE : WEIGHT_TYPED;
}

export function toCheckoutLine(i: CartItem): POSCheckoutLineRequest {
  return {
    productId: i.product.id, quantity: i.qty, discountPercentage: i.discount, batchNumber: i.batch, serialNumber: i.serial,
    unitPrice: i.customUnitPrice, weightSource: weightSource(i),
  };
}

export function productCode(p: ProductDTO): string {
  return p.barcode?.trim() ? p.barcode : p.reference?.trim() ? p.reference : (p.sku ?? '');
}

export function clientLabel(c: ClientDTO): string {
  return c.taxId?.trim() ? `${c.name} · NUIT ${c.taxId}` : (c.name ?? '');
}

/** Número digitado em PT (vírgula decimal) → number, ou NaN. */
export function parseDecimal(raw: string): number {
  const t = raw.trim().replace(/\s/g, '').replace(',', '.');
  return t === '' ? NaN : Number(t);
}

export const fmtQty = (v: number) => String(+v.toFixed(3)).replace('.', ',');

/** Gera um UUID mesmo em contextos sem crypto.randomUUID (HTTP simples). */
export function uuid(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) return crypto.randomUUID();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}
