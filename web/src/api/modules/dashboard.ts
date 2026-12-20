/**
 * Painel inicial — espelha desktop/client/DashboardApiClient.java e os métodos que DashboardDataCoordinator,
 * StrategicPulseWidget e SellerDashboardViewCoordinator chamam noutros *ApiClient do desktop.
 */
import { http } from '@/api/http';
import type {
  ApprovalRequestDTO, CashFlowForecastDTO, CreditRiskSummaryDTO, CrmSupportTicketDTO, ForensicAuditSummaryDTO, InvoiceDTO,
  OperationalPulseDTO, OrderDTO, POSSalesSummaryDTO, ProductBatchDTO, PurchaseDTO, QuotationDTO, SalesGoalProgressDTO,
  StockDTO, TreasuryAccountDTO,
} from '@/contracts/generated';

export const dashboardApi = {
  /** DashboardApiClient.getOperationalPulse */
  getOperationalPulse: () => http.get<OperationalPulseDTO>('/api/dashboard/operational-pulse'),

  // DashboardDataCoordinator.fetchDashboardData
  getAllAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),
  getAllInvoices: () => http.get<InvoiceDTO[]>('/api/comercial/invoices'),
  getPOSSalesSummary: (companyId: number, from: string | null, to: string | null) =>
    http.get<POSSalesSummaryDTO>('/api/comercial/pos-sales/summary', { query: { companyId, from, to } }),
  getPendingApprovals: () => http.get<ApprovalRequestDTO[]>('/api/approvals/pending'),
  getAllTickets: () => http.get<CrmSupportTicketDTO[]>('/api/crm/tickets'),
  getPurchasesByCompany: (companyId: number) => http.get<PurchaseDTO[]>('/api/purchases', { query: { companyId } }),
  getStocksByCompany: (companyId: number) => http.get<StockDTO[]>('/api/inventory/stocks', { query: { companyId } }),
  /** InventoryApiClient.findExpiringBatches — `before` = hoje + daysAhead. */
  findExpiringBatches: (companyId: number, before: string) =>
    http.get<ProductBatchDTO[]>('/api/inventory/batches/expiring', { query: { companyId, before } }),

  // StrategicPulseWidget
  getForensicSummary: () => http.get<ForensicAuditSummaryDTO>('/api/audit/forensic'),
  getCashFlowForecast: () => http.get<CashFlowForecastDTO>('/api/finance/forecast'),
  getCreditRiskSummary: () => http.get<CreditRiskSummaryDTO>('/api/comercial/credit-risk/summary'),
  getActiveGoalsSummary: (companyId: number) =>
    http.get<SalesGoalProgressDTO[]>('/api/performance/goals/active-summary', { query: { companyId } }),

  // SellerDashboardViewCoordinator.loadSnapshot
  getPendingOrdersByCompany: (companyId: number) => http.get<OrderDTO[]>('/api/comercial/orders/pending', { query: { companyId } }),
  getOpenQuotationsByCompany: (companyId: number) => http.get<QuotationDTO[]>('/api/comercial/quotations/open', { query: { companyId } }),
};
