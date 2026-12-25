/** Períodos e tendências — equivalente a DashboardPanel.PeriodFilter e DashboardTrendCalculator do desktop. */
import { fmtMoney, today } from '@/lib/format';

export type PeriodFilter = 'HOJE' | 'ESTA_SEMANA' | 'ESTE_MES' | 'ESTE_ANO' | 'TODOS';
export const PERIODS: Array<{ id: PeriodFilter; label: string }> = [
  { id: 'HOJE', label: 'Hoje' },
  { id: 'ESTA_SEMANA', label: 'Esta Semana' },
  { id: 'ESTE_MES', label: 'Este Mês' },
  { id: 'ESTE_ANO', label: 'Este Ano' },
  { id: 'TODOS', label: 'Todo o Período' },
];

export const NO_COMPARISON_LABEL = 'histórico';

export interface DateRange { from: string | null; to: string | null }
export interface ComparisonPeriod { current: DateRange; previous: DateRange | null; label: string }

/** yyyy-MM-dd ± dias (sem fuso horário). */
export function addDays(date: string, days: number): string {
  const d = new Date(`${date}T12:00:00`);
  d.setDate(d.getDate() + days);
  return toIso(d);
}
function toIso(d: Date): string {
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

export function resolvePeriods(filter: PeriodFilter, anchor = today()): ComparisonPeriod {
  switch (filter) {
    case 'HOJE': {
      const y = addDays(anchor, -1);
      return { current: { from: anchor, to: anchor }, previous: { from: y, to: y }, label: 'vs ontem' };
    }
    case 'ESTA_SEMANA':
      return { current: { from: addDays(anchor, -7), to: anchor }, previous: { from: addDays(anchor, -14), to: addDays(anchor, -7) }, label: 'vs semana anterior' };
    case 'ESTE_MES': {
      const start = anchor.slice(0, 8) + '01';
      const endPrev = addDays(start, -1);
      return { current: { from: start, to: anchor }, previous: { from: endPrev.slice(0, 8) + '01', to: endPrev }, label: 'vs mês anterior' };
    }
    case 'ESTE_ANO': {
      const start = anchor.slice(0, 4) + '-01-01';
      const endPrev = addDays(start, -1);
      return { current: { from: start, to: anchor }, previous: { from: endPrev.slice(0, 4) + '-01-01', to: endPrev }, label: 'vs ano anterior' };
    }
    default:
      return { current: { from: null, to: null }, previous: null, label: NO_COMPARISON_LABEL };
  }
}

export const hasComparison = (label: string | null | undefined) => !!label && label !== NO_COMPARISON_LABEL;

/** Data (yyyy-MM-dd) dentro do intervalo; datas nulas ficam de fora. */
export function inRange(date: string | null | undefined, r: DateRange): boolean {
  if (!date) return false;
  const d = date.slice(0, 10);
  if (r.from && d < r.from) return false;
  if (r.to && d > r.to) return false;
  return true;
}

/** ((actual − anterior) / anterior) × 100; null quando não há base ou o período actual ainda está parado. */
export function percentageChange(current: number, previous: number): number | null {
  // Both periods empty: there is nothing to compare, which is not the same as "no change".
  if (previous === 0) return null;
  if (current === 0) return null;
  return Math.round(((current - previous) * 1000) / Math.abs(previous)) / 10;
}

export function averageTicket(total: number, count: number): number {
  return count <= 0 || total <= 0 ? 0 : Math.round((total / count) * 100) / 100;
}

export function formatPercentage(p: number | null | undefined): string {
  if (p == null || p === 0) return '0,0%';
  return `${p > 0 ? '+' : ''}${p.toFixed(1).replace('.', ',')}%`;
}

/** Período parado: mostra o valor anterior em vez de um zero sem informação. */
export function activityHint(current: number, previous: number, label: string, activeText: string): string {
  if (current > 0 || !label.startsWith('vs ')) return activeText;
  const period = label.slice(3);
  return `${period.charAt(0).toUpperCase()}${period.slice(1)}: ${fmtMoney(previous)}`;
}

export const plural = (n: number, singular: string, pluralWord: string) => `${n} ${n === 1 ? singular : pluralWord}`;
