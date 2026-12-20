/**
 * Utilitários partilhados pelas páginas dos módulos de sector (gui/SectorModules.java do desktop).
 * Não é uma rota (não tem index.tsx): só é importado pelas páginas dos sectores.
 */
import { useApi } from '@/hooks/api';
import { sectorLookups } from '@/api/modules/sectorLookups';
import { Select, type SelectProps } from '@/components/ui';

const LONG = { staleTime: 5 * 60_000 };

export const useClients = () => useApi(['sector', 'lookups', 'clients'], sectorLookups.getAllClients, LONG);
export const useProducts = () => useApi(['sector', 'lookups', 'products'], sectorLookups.getAllProducts, LONG);
export const useCategories = () => useApi(['sector', 'lookups', 'categories'], sectorLookups.getActiveCategories, LONG);
export const useWarehouses = () => useApi(['sector', 'lookups', 'warehouses'], sectorLookups.getWarehousesByCompany, LONG);
export const useSalesWarehouses = () => useApi(['sector', 'lookups', 'sales-warehouses'], sectorLookups.getSalesWarehousesByCompany, LONG);
export const useTreasuryAccounts = () => useApi(['sector', 'lookups', 'treasury-accounts'], sectorLookups.getAllAccounts, LONG);

/** Converte o texto de um campo numérico (aceita vírgula decimal) — null quando vazio ou inválido. */
export function parseNum(v: string | number | null | undefined): number | null {
  if (v === null || v === undefined) return null;
  if (typeof v === 'number') return Number.isFinite(v) ? v : null;
  const t = v.trim().replace(/\s/g, '').replace(',', '.');
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
}

export const sum = <T,>(rows: T[] | null | undefined, f: (r: T) => number | null | undefined) =>
  (rows ?? []).reduce((acc, r) => acc + (Number(f(r) ?? 0) || 0), 0);

/** Início do mês corrente (yyyy-MM-dd). */
export function monthStart(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`;
}

/** Parte de data (yyyy-MM-dd) de um LocalDate/LocalDateTime/Instant do backend. */
export function datePart(v: string | null | undefined): string {
  if (!v) return '';
  if (v.length >= 10 && /^\d{4}-\d{2}-\d{2}/.test(v) && !/[zZ]|[+-]\d{2}:\d{2}$/.test(v)) return v.slice(0, 10);
  const d = new Date(v);
  if (Number.isNaN(d.getTime())) return v.slice(0, 10);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

/** Selector de opções vindas de uma lista (clientes, produtos, armazéns…). */
export function EntitySelect<T>({ items, getId, getLabel, value, onChange, ...rest }: Omit<SelectProps, 'value' | 'onChange' | 'options'> & {
  items: T[] | undefined; getId: (t: T) => number | null | undefined; getLabel: (t: T) => string;
  value: number | null | undefined; onChange: (id: number | null) => void;
}) {
  return (
    <Select {...rest} value={value ?? ''} onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null)}
      options={(items ?? []).filter((t) => getId(t) != null).map((t) => ({ value: getId(t)!, label: getLabel(t) }))} />
  );
}

