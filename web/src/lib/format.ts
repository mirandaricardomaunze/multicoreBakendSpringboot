import { enumLabel } from './enumLabels';
/** Formatação PT-MZ — equivalente a DisplayNumbers / DisplayLocale do desktop. */
const money = new Intl.NumberFormat('pt-MZ', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const qty = new Intl.NumberFormat('pt-MZ', { maximumFractionDigits: 3 });
const int = new Intl.NumberFormat('pt-MZ', { maximumFractionDigits: 0 });

type Num = number | string | null | undefined;
const n = (v: Num) => (v === null || v === undefined || v === '' ? null : Number(v));

/** Símbolo mostrado ao utilizador: o metical aparece sempre como "MT", mesmo quando a API devolve o código ISO (MZN). */
const CURRENCY_SYMBOL: Record<string, string> = { MZN: 'MT' };

/** 1 234,50 MT */
export function fmtMoney(v: Num, currency = 'MT'): string {
  const x = n(v);
  // No-break space: the currency never ends up alone on the next line.
  return x === null || Number.isNaN(x) ? '—' : `${money.format(x)}\u00a0${CURRENCY_SYMBOL[currency] ?? currency}`.trim();
}
export function fmtNumber(v: Num): string {
  const x = n(v);
  return x === null || Number.isNaN(x) ? '—' : qty.format(x);
}
export function fmtInt(v: Num): string {
  const x = n(v);
  return x === null || Number.isNaN(x) ? '—' : int.format(x);
}
export function fmtPercent(v: Num, digits = 1): string {
  const x = n(v);
  return x === null || Number.isNaN(x) ? '—' : `${x.toFixed(digits).replace('.', ',')}%`;
}
export function fmtDate(v: string | null | undefined): string {
  if (!v) return '—';
  const d = new Date(v.length === 10 ? `${v}T00:00:00` : v);
  return Number.isNaN(d.getTime()) ? v : d.toLocaleDateString('pt-PT');
}
export function fmtDateTime(v: string | null | undefined): string {
  if (!v) return '—';
  const d = new Date(v);
  return Number.isNaN(d.getTime()) ? v : d.toLocaleString('pt-PT', { dateStyle: 'short', timeStyle: 'short' });
}
/** yyyy-MM-dd de hoje (para filtros e inputs type=date). */
export function today(): string {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
export function daysAgo(days: number): string {
  const d = new Date(Date.now() - days * 86400000);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}
export function firstDayOfMonth(): string {
  return today().slice(0, 8) + '01';
}
/** Rótulo legível para enums (PENDING_APPROVAL → Pending approval) quando não há tradução. */
/** Código técnico → texto PT-MZ (dicionário central; à falta dele, frase legível). */
export function humanize(v: string | null | undefined): string {
  return enumLabel(v);
}
