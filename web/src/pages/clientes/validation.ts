/** Mesmas regras de contracts/.../ValidationPatterns.java (usadas pelo FormField do desktop). */
const EMAIL_RE = /^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\.[A-Za-z]{2,})$/;

export function isValidEmail(email: string): boolean {
  const t = email.trim();
  return !!t && EMAIL_RE.test(t);
}

/** NUIT moçambicano: 9 dígitos com dígito de controlo módulo 11; 999999999 = Consumidor Final. */
export function isValidNuit(nuit: string): boolean {
  const t = nuit.trim().replace(/[ -]/g, '');
  if (!/^\d{9}$/.test(t)) return false;
  if (t === '999999999') return true;
  const weights = [9, 8, 7, 6, 5, 4, 3, 2];
  let sum = 0;
  for (let i = 0; i < 8; i++) sum += Number(t[i]) * weights[i];
  const r = sum % 11;
  const check = r < 2 ? 0 : 11 - r;
  return Number(t[8]) === check;
}

/** "30 dias" / "Pronto pagamento" — ClientesOperationsCoordinator.formatTerms */
export function formatTerms(days: number): string {
  if (!days) return 'Pronto pagamento';
  return days === 1 ? '1 dia' : `${days} dias`;
}

/** Converte texto monetário PT ("1 234,50" ou "1234.50") em número; null se vazio, NaN se inválido. */
export function parseAmount(raw: string): number | null {
  const t = raw.trim().replace(/\s/g, '');
  if (!t) return null;
  const normalized = t.includes(',') ? t.replace(/\./g, '').replace(',', '.') : t;
  const n = Number(normalized);
  return Number.isFinite(n) ? n : NaN;
}
