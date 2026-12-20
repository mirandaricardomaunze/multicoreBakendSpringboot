import { enumLabel } from './enumLabels';
/** Tradução PT-MZ dos estados mais comuns dos documentos do backend. */
export const STATUS_LABELS: Record<string, string> = {
  DRAFT: 'Rascunho', PENDING: 'Pendente', PENDING_APPROVAL: 'Aguarda aprovação', SUBMITTED: 'Submetido',
  APPROVED: 'Aprovado', REJECTED: 'Rejeitado', CANCELLED: 'Cancelado', CANCELED: 'Cancelado', VOIDED: 'Anulado', VOID: 'Anulado',
  ISSUED: 'Emitido', PAID: 'Pago', PARTIALLY_PAID: 'Parcialmente pago', PARTIAL: 'Parcial', OVERDUE: 'Vencido', OPEN: 'Aberto', CLOSED: 'Fechado',
  CONFIRMED: 'Confirmado', DELIVERED: 'Entregue', PARTIALLY_DELIVERED: 'Entregue parcialmente', IN_PROGRESS: 'Em curso',
  COMPLETED: 'Concluído', DONE: 'Concluído', ACTIVE: 'Activo', INACTIVE: 'Inactivo', SUSPENDED: 'Suspenso', EXPIRED: 'Expirado',
  IN_TRANSIT: 'Em trânsito', RECEIVED: 'Recebido', PARTIALLY_RECEIVED: 'Recebido parcialmente', SENT: 'Enviado', ORDERED: 'Encomendado',
  CONVERTED: 'Convertido', ACCEPTED: 'Aceite', INVOICED: 'Facturado', READY: 'Pronto', NEW: 'Novo', RESOLVED: 'Resolvido',
  SCHEDULED: 'Agendado', POSTED: 'Lançado', RECONCILED: 'Reconciliado', TERMINATED: 'Terminado', ON_HOLD: 'Em espera',
};
export const ROLE_LABELS: Record<string, string> = {
  ADMIN: 'Administrador', MANAGER: 'Gestor', SELLER: 'Vendedor', CASHIER: 'Caixa', ACCOUNTANT: 'Contabilista',
  WAREHOUSE: 'Armazém', EMPLOYEE: 'Funcionário', VIEWER: 'Consulta',
};
export function statusLabel(s: string | null | undefined): string {
  if (!s) return '—';
  return STATUS_LABELS[s] ?? enumLabel(s);
}
export function statusTone(s: string | null | undefined): 'green' | 'red' | 'amber' | 'blue' | 'slate' {
  if (!s) return 'slate';
  if (/APPROVED|PAID|COMPLETED|DONE|ACTIVE|DELIVERED|RECEIVED|CONFIRMED|ISSUED|POSTED|RECONCILED|RESOLVED|ACCEPTED|INVOICED/.test(s)) return 'green';
  if (/REJECT|CANCEL|VOID|OVERDUE|EXPIRED|SUSPENDED|TERMINATED|FAILED|ERROR/.test(s)) return 'red';
  if (/PENDING|PARTIAL|DRAFT|ON_HOLD|SUBMITTED|IN_TRANSIT|WAITING/.test(s)) return 'amber';
  if (/OPEN|IN_PROGRESS|SENT|ORDERED|SCHEDULED|NEW|READY/.test(s)) return 'blue';
  return 'slate';
}
