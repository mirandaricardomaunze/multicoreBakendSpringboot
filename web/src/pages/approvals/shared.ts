/** Rótulos e filtros partilhados do centro de aprovações (ApprovalsOperationsCoordinator). */
import { ROLE_LABELS } from '@/lib/labels';

export function humanType(documentType?: string | null): string {
  if (!documentType) return 'Documento';
  switch (documentType.toUpperCase()) {
    case 'ORDER': return 'Encomenda';
    case 'INVOICE': return 'Fatura';
    case 'EXPENSE': case 'EXPENSE_CLAIM': return 'Despesa';
    case 'STOCK_TRANSFER': case 'TRANSFER': return 'Transferência de Stock';
    case 'STOCK_WASTE': case 'WASTE': return 'Quebra de Stock';
    case 'PURCHASE_ORDER': case 'PURCHASE': return 'Ordem de Compra';
    default: return documentType;
  }
}

export function humanRole(role?: string | null): string {
  if (!role) return '—';
  return ROLE_LABELS[role] ?? role;
}

