/**
 * Vendas em espera deste posto — equivalente a PosSuspendedSaleStore (ficheiro local no desktop).
 * Na web ficam no localStorage do navegador: não são documento, não reservam stock e não têm efeito fiscal.
 * Guardam só identificadores, para que preço e IVA sejam os do momento em que se retoma.
 */
export interface SuspendedLine {
  productId: number; productName: string; quantity: number; discount: number;
  batch: string | null; serial: string | null; note: string; customUnitPrice: number | null;
}
export interface SuspendedSale {
  id: string; companyId: number; operator: string; suspendedAt: string;
  clientId: number | null; clientName: string; warehouseId: number | null;
  quotationId: number | null; quotationNumber: string | null; total: number; lines: SuspendedLine[];
}

const KEY = 'multicore-web-pos-suspended-sales';

function readAll(): SuspendedSale[] {
  try {
    const raw = localStorage.getItem(KEY);
    const list = raw ? (JSON.parse(raw) as SuspendedSale[]) : [];
    return Array.isArray(list) ? list : [];
  } catch {
    return [];
  }
}
function writeAll(list: SuspendedSale[]) {
  try {
    localStorage.setItem(KEY, JSON.stringify(list));
  } catch {
    throw new Error('Não foi possível gravar a venda em espera neste posto.');
  }
}

export const suspendedStore = {
  forCompany: (companyId: number) => readAll().filter((s) => s.companyId === companyId),
  add: (sale: SuspendedSale) => writeAll([...readAll(), sale]),
  remove: (id: string) => writeAll(readAll().filter((s) => s.id !== id)),
};
