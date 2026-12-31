/**
 * Espelha desktop/client/ApprovalApiClient.java, mais as leituras usadas pelo dossiê de decisão
 * (ApprovalDocumentDetailsView): StockTransferApiClient.findById/renderTransfer,
 * CommercialOrderApiClient.getOrderById e PrintApiClient (impressão sensível com reimpressão autorizada).
 */
import { http } from '@/api/http';
import type {
  ApprovalActionDTO, ApprovalLimitsDTO, ApprovalRequestDTO, DocumentPrintStatusDTO, InvoiceDTO, OrderDTO, ReprintAuthorizationRequest,
  SensitiveDocumentType, StockTransferDTO, UpdateApprovalLimitsRequest,
} from '@/contracts/generated';

export const approvalsApi = {
  getPendingRequests: () => http.get<ApprovalRequestDTO[]>('/api/approvals/pending'),
  getAllRequests: () => http.get<ApprovalRequestDTO[]>('/api/approvals'),
  approveRequest: (id: number, comments: string) =>
    http.post<ApprovalRequestDTO>(`/api/approvals/${id}/approve`, { comments } satisfies ApprovalActionDTO),
  rejectRequest: (id: number, reason: string) =>
    http.post<ApprovalRequestDTO>(`/api/approvals/${id}/reject`, { comments: reason } satisfies ApprovalActionDTO),
  /** ApprovalApiClient.getLimits: the company's approval limits. */
  getLimits: () => http.get<ApprovalLimitsDTO>('/api/approvals/limits'),
  /** ApprovalApiClient.updateLimits: administrator only. */
  updateLimits: (req: UpdateApprovalLimitsRequest) => http.put<ApprovalLimitsDTO>('/api/approvals/limits', req),

  /** StockTransferApiClient.findById */
  getTransfer: (id: number) => http.get<StockTransferDTO>(`/api/inventory/transfers/${id}`),
  /** StockTransferApiClient.renderTransfer */
  renderTransfer: (id: number) => http.getBlob(`/api/print/stock-transfer/${id}`),
  /** CommercialOrderApiClient.getOrderById */
  getOrder: (id: number) => http.get<OrderDTO>(`/api/comercial/orders/${id}`),
  /** The invoice behind a discount approval: lines, prices and discount. */
  getInvoice: (id: number) => http.get<InvoiceDTO>(`/api/comercial/invoices/${id}`),

  /** PrintApiClient.getPrintStatus */
  getPrintStatus: (type: SensitiveDocumentType, documentId: number) =>
    http.get<DocumentPrintStatusDTO>(`/api/print/status/${type}/${documentId}`),
  /** PrintApiClient.reprint */
  reprint: (type: SensitiveDocumentType, documentId: number, req: ReprintAuthorizationRequest) =>
    http.postForBlob(`/api/print/${type}/${documentId}/reprint`, req),
};
