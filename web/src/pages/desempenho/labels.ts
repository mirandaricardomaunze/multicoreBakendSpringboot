/** PerformanceControls.human* e rótulos de estado dos separadores do desktop. */
import type { AlertLevel, BonusStatus, BonusType, GoalPeriod, GoalScope, GoalStatus } from '@/contracts/generated';
import type { Tone } from '@/components/ui';
import { fmtMoney } from '@/lib/format';

export const PERIOD_LABELS: Record<GoalPeriod, string> = { MONTHLY: 'Mensal', QUARTERLY: 'Trimestral', SEMIANNUAL: 'Semestral', ANNUAL: 'Anual' };
export const SCOPE_LABELS: Record<GoalScope, string> = {
  COMPANY: 'Empresa Inteira', BUSINESS_UNIT: 'Por Unidade de Negócio', WAREHOUSE: 'Por Armazém',
  CATEGORY: 'Por Categoria', PRODUCT: 'Por Produto', EMPLOYEE: 'Por Vendedor / Trabalhador',
};
export const BONUS_TYPE_LABELS: Record<BonusType, string> = {
  FIXED: 'Valor Fixo (MT)', PERCENTAGE_OF_REVENUE: 'Percentual da Receita (%)', PERCENTAGE_OF_MARGIN: 'Percentual da Margem Bruta (%)',
};
export const GOAL_STATUS: Record<GoalStatus, { label: string; tone: Tone }> = {
  ACTIVE: { label: 'Activa', tone: 'blue' }, ACHIEVED: { label: 'Atingida', tone: 'green' },
  MISSED: { label: 'Não Atingida', tone: 'red' }, CANCELLED: { label: 'Cancelada', tone: 'slate' },
};
export const BONUS_STATUS: Record<BonusStatus, { label: string; tone: Tone }> = {
  PENDING: { label: 'Pendente', tone: 'amber' }, APPROVED: { label: 'Aprovado', tone: 'blue' },
  PAID: { label: 'Pago', tone: 'green' }, CANCELLED: { label: 'Cancelado', tone: 'slate' },
};
export const ALERTS: Record<AlertLevel, { label: string; tone: Tone }> = {
  NONE: { label: 'Meta no Prazo', tone: 'green' }, CAUTION: { label: 'Atenção (Ritmo Lento)', tone: 'amber' },
  LATE: { label: 'Meta Atrasada', tone: 'red' }, CRITICAL: { label: 'Atraso Crítico', tone: 'red' },
};

/** GoalsTab.formatBonus */
export function formatBonus(type?: BonusType | null, value?: number | null, cap?: number | null): string {
  if (!type || value == null) return '-';
  let s = type === 'FIXED' ? fmtMoney(value) : type === 'PERCENTAGE_OF_REVENUE' ? `${value}% da Receita` : `${value}% da Margem`;
  if (cap != null && cap > 0) s += ` (tecto ${fmtMoney(cap)})`;
  return s;
}
