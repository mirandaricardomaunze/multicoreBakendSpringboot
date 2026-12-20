/** Leitura e arredondamento de números (MoneyField/DecimalField do desktop). Fonte única para todas as páginas. */

/** Lê números escritos com vírgula ou ponto ("1.234,50", "1,234.50", "12,5"). Vazio ou inválido → null. */
export function toNum(raw: string | number | null | undefined): number | null {
  if (raw === null || raw === undefined) return null;
  if (typeof raw === 'number') return Number.isFinite(raw) ? raw : null;
  let s = raw.replace(/[^0-9,.-]/g, '').trim();
  if (!s) return null;
  if (s.includes(',') && s.includes('.')) {
    s = s.lastIndexOf(',') > s.lastIndexOf('.') ? s.replace(/\./g, '').replace(',', '.') : s.replace(/,/g, '');
  } else s = s.replace(',', '.');
  const n = Number(s);
  return Number.isFinite(n) ? n : null;
}
/** Como toNum, mas vazio ou inválido → 0 (totais e linhas de documento). */
export const toNumOr0 = (raw: string | number | null | undefined): number => toNum(raw) ?? 0;
export const round2 = (n: number) => Math.round(n * 100) / 100;
export const uuid = () => crypto.randomUUID();
