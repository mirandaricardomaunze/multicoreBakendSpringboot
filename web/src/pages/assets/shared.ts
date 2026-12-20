import type { AssetCategory, AssetStatus } from '@/contracts/generated';

/** AssetCategory.label() / defaultAnnualRate() do contrato Java. */
export const CATEGORY: Record<AssetCategory, { label: string; rate: number }> = {
  BUILDINGS: { label: 'Edifícios & Construções', rate: 0.02 },
  VEHICLES: { label: 'Viaturas & Meios de Transporte', rate: 0.2 },
  MACHINERY: { label: 'Equipamentos & Máquinas Industriais', rate: 0.15 },
  IT_EQUIPMENT: { label: 'Equipamento Informático & Servidores', rate: 0.3333 },
  FURNITURE: { label: 'Mobiliário & Instalações de Escritório', rate: 0.1 },
  OTHER: { label: 'Outros Investimentos Corpóreos', rate: 0.1 },
};

/** AssetStatus.label(). */
export const STATUS: Record<AssetStatus, { label: string; tone: 'green' | 'blue' | 'slate' | 'amber' | 'red' }> = {
  ACTIVE: { label: 'Em Operação', tone: 'green' },
  DEPRECIATING: { label: 'Em Depreciação', tone: 'blue' },
  FULLY_DEPRECIATED: { label: 'Totalmente Depreciado', tone: 'slate' },
  MAINTENANCE: { label: 'Em Manutenção', tone: 'amber' },
  WRITTEN_OFF: { label: 'Abatido', tone: 'red' },
  SOLD: { label: 'Alienado / Vendido', tone: 'slate' },
};

export function parseNumber(text: string): number | null {
  const t = text.trim().replace(/\s/g, '');
  if (!t) return null;
  const n = Number(t.includes(',') && !t.includes('.') ? t.replace(',', '.') : t.replace(/,/g, ''));
  return Number.isFinite(n) ? n : null;
}
