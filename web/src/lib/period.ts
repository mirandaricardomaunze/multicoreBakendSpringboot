/**
 * Período canónico dos filtros (TableFilter.periodCombo + TableFilterMatcher.matchesPeriod do desktop).
 * Fonte única: todas as listas filtram por estes códigos — nenhuma página define a sua própria lista.
 */
import { daysAgo, firstDayOfMonth, today } from './format';

export type PeriodCode = '' | 'TODAY' | 'YESTERDAY' | 'WEEK' | 'LAST7' | 'MONTH' | 'LAST30' | 'YEAR';

export const PERIOD_OPTIONS: Array<{ value: PeriodCode; label: string }> = [
  { value: '', label: 'Todo o período' }, { value: 'TODAY', label: 'Hoje' }, { value: 'YESTERDAY', label: 'Ontem' },
  { value: 'WEEK', label: 'Esta semana' }, { value: 'LAST7', label: 'Últimos 7 dias' }, { value: 'MONTH', label: 'Este mês' },
  { value: 'LAST30', label: 'Últimos 30 dias' }, { value: 'YEAR', label: 'Este ano' },
];

/** Segunda-feira desta semana (yyyy-MM-dd). */
function monday(): string {
  return daysAgo((new Date().getDay() + 6) % 7);
}

/** Intervalo [from, to] (yyyy-MM-dd) do período; `null` = sem limite (Todo o período). */
export function periodRange(period: string): { from: string | null; to: string | null } {
  const t = today();
  switch (period) {
    case 'TODAY': return { from: t, to: t };
    case 'YESTERDAY': { const y = daysAgo(1); return { from: y, to: y }; }
    case 'WEEK': return { from: monday(), to: t };
    case 'LAST7': return { from: daysAgo(6), to: t };
    case 'MONTH': return { from: firstDayOfMonth(), to: t };
    case 'LAST30': return { from: daysAgo(29), to: t };
    case 'YEAR': return { from: `${t.slice(0, 4)}-01-01`, to: t };
    default: return { from: null, to: null };
  }
}

/** A data (ISO, com ou sem hora) cai no período? Sem período escolhido, tudo passa; sem data, nada passa. */
export function inPeriod(dateTime: string | null | undefined, period: string): boolean {
  if (!period) return true;
  if (!dateTime) return false;
  const { from, to } = periodRange(period);
  const d = dateTime.slice(0, 10);
  return (!from || d >= from) && (!to || d <= to);
}
