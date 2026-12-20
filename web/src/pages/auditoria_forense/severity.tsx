/** Semáforo de severidade — ForensicCellRenderer do desktop. */
import { Badge } from '@/components/ui';
import type { ForensicCategory, ForensicSeverity } from '@/contracts/generated';

export const SEVERITY_LABELS: Record<ForensicSeverity, string> = { CRITICAL: 'Crítica', SUSPICIOUS: 'Suspeita', INFO: 'Informativa' };

export const CATEGORY_OPTIONS: Array<{ value: ForensicCategory; label: string }> = [
  { value: 'DOC_CANCELLATION', label: 'Cancelamento de Documentos' },
  { value: 'EXCESSIVE_DISCOUNT', label: 'Desconto Excessivo' },
  { value: 'STOCK_SHRINKAGE', label: 'Quebra / Desvio de Stock' },
  { value: 'CREDIT_OVERRIDE', label: 'Risco / Excepção de Crédito' },
  { value: 'PAYMENT_VOID', label: 'Anulação de Pagamento' },
  { value: 'AUDIT_SECURITY', label: 'Segurança e Auditoria' },
];

export function SeverityBadge({ severity }: { severity?: ForensicSeverity | null }) {
  const s = severity ?? 'INFO';
  return <Badge tone={s === 'CRITICAL' ? 'red' : s === 'SUSPICIOUS' ? 'amber' : 'slate'}>{SEVERITY_LABELS[s]}</Badge>;
}
