
/** Valor digitado (aceita 1.234,56 / 1,234.56 / 1234.56) — equivalente ao parseAmountSafe do desktop. */
export function parseAmount(text: string | null | undefined): number | null {
  if (text == null) return null;
  let clean = String(text).replace(/[^0-9,.-]/g, '').trim();
  if (!clean) return null;
  if (clean.includes(',') && clean.includes('.')) {
    clean = clean.lastIndexOf(',') > clean.lastIndexOf('.') ? clean.replace(/\./g, '').replace(',', '.') : clean.replace(/,/g, '');
  } else if (clean.includes(',')) clean = clean.replace(',', '.');
  const n = Number(clean);
  return Number.isFinite(n) ? n : null;
}

/** Data em vários formatos (yyyy-MM-dd, dd/MM/yyyy, dd-MM-yyyy, yyyy/MM/dd) → yyyy-MM-dd. */
export function parseDate(text: string | null | undefined, fallback: string): string {
  const t = (text ?? '').trim();
  if (!t) return fallback;
  let m = /^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$/.exec(t);
  if (m) return `${m[1]}-${m[2].padStart(2, '0')}-${m[3].padStart(2, '0')}`;
  m = /^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$/.exec(t);
  if (m) return `${m[3]}-${m[2].padStart(2, '0')}-${m[1].padStart(2, '0')}`;
  return fallback;
}

export { useIsAdmin } from '@/hooks/useAccess';

export function accountTypeLabel(t?: string | null): string {
  return t === 'CASH' ? 'Caixa' : t === 'BANK' ? 'Banco' : '—';
}
