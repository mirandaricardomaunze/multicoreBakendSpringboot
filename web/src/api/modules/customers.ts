/**
 * Clientes — espelha desktop/client/CommercialClientApiClient.java, AccountStatementApiClient.java (parte cliente),
 * CreditRiskApiClient.java, o radar de cobranças de CommercialInvoiceApiClient.java e PrintApiClient.renderTable.
 */
import { http } from '@/api/http';
import { useSession } from '@/auth/session';
import type {
  AgingSummaryDTO, ApprovalRequestDTO, ClientCreditEligibilityDTO, ClientCreditRiskDTO, ClientDTO,
  CollectionRadarItemDTO, CollectionRadarSummaryDTO, CollectionReminderTemplateDTO, CreditExceptionApprovalRequest,
  CreditRiskSummaryDTO, CustomerStatementDTO, DebtCollectionNoticeDTO, EmailDispatchResultDTO, SendStatementEmailRequest,
  TableExportRequest,
} from '@/contracts/generated';

/** CommercialClientApiClient.SaveClientRequest (record interno do desktop). */
export interface SaveClientRequest {
  name: string;
  taxId: string;
  email: string | null;
  address: string;
  paymentTermsDays: number;
  creditLimit: number | null;
}

const activeCompany = () => useSession.getState().activeCompanyId ?? undefined;

/** CommercialClientApiClient */
export const customersApi = {
  getClients: () => http.get<ClientDTO[]>('/api/comercial/clients'),
  getClientCreditEligibility: (clientId: number) =>
    http.get<ClientCreditEligibilityDTO>(`/api/comercial/clients/${clientId}/credit-eligibility`),
  createClient: (req: SaveClientRequest) => http.post<ClientDTO>('/api/comercial/clients', req),
  updateClient: (id: number, req: SaveClientRequest) => http.put<ClientDTO>(`/api/comercial/clients/${id}`, req),
  getReceivablesAging: () => http.get<AgingSummaryDTO>('/api/comercial/receivables/aging'),
  deleteClient: (id: number) => http.delete(`/api/comercial/clients/${id}`),
};

/** AccountStatementApiClient (extracto de cliente) */
export const customerStatementsApi = {
  getCustomerStatement: (clientId: number, startDate?: string, endDate?: string) =>
    http.get<CustomerStatementDTO>('/api/comercial/statements/customer', { query: { clientId, startDate, endDate } }),
  getCustomerStatementPdf: (clientId: number, startDate?: string, endDate?: string) =>
    http.getBlob('/api/comercial/statements/customer/pdf', 'application/pdf', { query: { clientId, startDate, endDate } }),
  sendCustomerStatementEmail: (req: SendStatementEmailRequest) =>
    http.post<EmailDispatchResultDTO>('/api/comercial/statements/customer/email', req),
};

/** CreditRiskApiClient */
export const creditRiskApi = {
  getSummary: (reference?: string) =>
    http.get<CreditRiskSummaryDTO>('/api/comercial/credit-risk/summary', { query: { reference } }),
  getClientsRisk: (reference?: string) =>
    http.get<ClientCreditRiskDTO[]>('/api/comercial/credit-risk/clients', { query: { reference } }),
  getNotice: (clientId: number, reference?: string) =>
    http.get<DebtCollectionNoticeDTO>('/api/comercial/credit-risk/notice', { query: { clientId, reference } }),
  getNoticePdf: (clientId: number, reference?: string) =>
    http.getBlob('/api/comercial/credit-risk/notice/pdf', 'application/pdf', { query: { clientId, reference } }),
  requestCreditException: (req: CreditExceptionApprovalRequest) =>
    http.post<ApprovalRequestDTO>('/api/comercial/credit-risk/exception-request', req),
};

/** Radar de cobranças — CommercialInvoiceApiClient (via ComercialApiClient) */
export const collectionRadarApi = {
  getCollectionRadarSummary: () =>
    http.get<CollectionRadarSummaryDTO>('/api/comercial/radar/summary', { query: { companyId: activeCompany() } }),
  getCollectionRadarItems: (bucket?: string) =>
    http.get<CollectionRadarItemDTO[]>('/api/comercial/radar/items', { query: { companyId: activeCompany(), bucket } }),
  getCollectionReminderTemplate: (invoiceId: number, channel: 'WHATSAPP' | 'EMAIL' | 'SMS') =>
    http.get<CollectionReminderTemplateDTO>(`/api/comercial/radar/invoices/${invoiceId}/reminder`, { query: { channel } }),
};

/** PrintApiClient.renderTable — "Exportar PDF" de uma listagem (TableExportAction). */
export const customersPrintApi = {
  renderTable: (req: TableExportRequest) =>
    http.postForBlob('/api/print/table', req, 'application/pdf', { query: { companyId: activeCompany() } }),
};
