/**
 * Leituras agregadas pelo NotificationFeed do desktop (sino + página de notificações).
 * Cada função espelha o método do *ApiClient.java indicado.
 */
import { http } from '@/api/http';
import type {
  ApprovalRequestDTO, BudgetAlertDTO, ChangeVersionDTO, ContractAlertsDTO, CreditRiskSummaryDTO, EmployeeDocumentDTO,
  ExpiredWorkerAlertDTO, MissingHealthExamDTO, MySubscriptionDTO, OccupationalHealthExamDTO, OnlineShopUnbilledOrderDTO,
  PayrollLiabilityDTO, ProductBatchDTO, SalesGoalProgressDTO, StockDTO, StockTransferDTO, StockWasteDTO, SystemAlertIncidentDTO,
  WebhookAlertDTO,
} from '@/contracts/generated';

export const notificationsApi = {
  /** ApprovalApiClient.getPendingRequests */
  pendingApprovals: () => http.get<ApprovalRequestDTO[]>('/api/approvals/pending'),
  /** InventoryApiClient.getStocksByCompany */
  stocksByCompany: (companyId: number) => http.get<StockDTO[]>('/api/inventory/stocks', { query: { companyId } }),
  /** InventoryApiClient.findExpiringBatches (before = hoje + daysAhead) */
  expiringBatches: (companyId: number, before: string) =>
    http.get<ProductBatchDTO[]>('/api/inventory/batches/expiring', { query: { companyId, before } }),
  /** StockWasteApiClient.findByCompany */
  stockWaste: (companyId: number, status?: string) => http.get<StockWasteDTO[]>('/api/inventory/waste', { query: { companyId, status } }),
  /** StockTransferApiClient.findInTransit */
  inTransit: (companyId: number) => http.get<StockTransferDTO[]>('/api/inventory/transfers/in-transit', { query: { companyId } }),
  /** MySubscriptionApiClient.getMySubscription */
  mySubscription: () => http.get<MySubscriptionDTO>('/api/subscription/me'),
  /** HRContractApiClient.getContractAlerts */
  contractAlerts: () => http.get<ContractAlertsDTO>('/api/hr/contracts/alerts'),
  /** HRPayrollApiClient.getPayrollLiabilityAlerts */
  payrollLiabilityAlerts: () => http.get<PayrollLiabilityDTO[]>('/api/hr/payroll/liabilities/alerts'),
  /** HREmployeeApiClient.getExpiringEmployeeDocuments */
  expiringEmployeeDocuments: () => http.get<EmployeeDocumentDTO[]>('/api/hr/employee-documents/expiring'),
  /** HREmployeeApiClient.getExpiringOccupationalHealthExams */
  expiringHealthExams: () => http.get<OccupationalHealthExamDTO[]>('/api/hr/occupational-health/expiring'),
  /** HREmployeeApiClient.getEmployeesMissingHealthExam */
  missingHealthExams: () => http.get<MissingHealthExamDTO[]>('/api/hr/occupational-health/missing'),
  /** QualityApiClient.getExpiredWorkerAlerts */
  expiredWorkerAlerts: (companyId: number) => http.get<ExpiredWorkerAlertDTO[]>('/api/quality/expired-workers', { query: { companyId } }),
  /** PerformanceApiClient.getActiveGoalsSummary */
  activeGoalsSummary: (companyId: number) => http.get<SalesGoalProgressDTO[]>('/api/performance/goals/active-summary', { query: { companyId } }),
  /** CreditRiskApiClient.getSummary */
  creditRiskSummary: (reference: string) => http.get<CreditRiskSummaryDTO>('/api/comercial/credit-risk/summary', { query: { reference } }),
  /** SystemMonitoringApiClient.getIncidents */
  incidents: () => http.get<SystemAlertIncidentDTO[]>('/api/monitoring/incidents'),
  /** AccountingApiClient.getBudgetAlerts */
  budgetAlerts: (year: number) => http.get<BudgetAlertDTO[]>('/api/accounting/budgets/alerts', { query: { year } }),
  /** WebhookApiClient.alerts */
  webhookAlerts: () => http.get<WebhookAlertDTO[]>('/api/integrations/webhooks/alerts'),
  /** OnlineShopApiClient.unbilledOrders */
  onlineShopUnbilled: () => http.get<OnlineShopUnbilledOrderDTO[]>('/api/online-shop/orders/unbilled'),
  /** ChangeFeedApiClient.current — contador de alterações da empresa activa. */
  changes: () => http.get<ChangeVersionDTO>('/api/changes'),
};
