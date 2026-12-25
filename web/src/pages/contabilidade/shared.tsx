import type { ReactNode } from 'react';
import { DateRangeFields } from '@/components/ui';

export const MONTHS = ['Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho', 'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro'];

export { useIsAdmin, useIsManager } from '@/hooks/useAccess';

export const DateRange = DateRangeFields;

export function parseNumber(text: string): number | null {
  const t = text.trim().replace(/\s/g, '');
  if (!t) return null;
  let c = t;
  if (c.includes(',') && c.includes('.')) c = c.lastIndexOf(',') > c.lastIndexOf('.') ? c.replace(/\./g, '').replace(',', '.') : c.replace(/,/g, '');
  else if (c.includes(',')) c = c.replace(',', '.');
  const n = Number(c);
  return Number.isFinite(n) ? n : null;
}

export const natureLabel = (n?: string | null) => (n ? n.charAt(0) + n.slice(1).toLowerCase() : '—');

/** CostCenterCombo.centerForAccount: o centro só segue nas contas das classes 6 e 7. */
export function centerForAccount(code: string, centerId: number | null): number | null {
  const c = code.trim();
  return centerId != null && (c.startsWith('6') || c.startsWith('7')) ? centerId : null;
}

export function Summary({ children }: { children: ReactNode }) {
  return <div className="mt-3 rounded-lg bg-thead px-4 py-2 text-sm text-slate-600 dark:text-slate-300">{children}</div>;
}
