/**
 * Ponto de venda — espelha desktop/client/POSApiClient.java e os métodos que o POSPanel usa de
 * CommercialProductApiClient, CommercialClientApiClient, CommercialQuotationApiClient, CommercialInvoiceApiClient,
 * InventoryApiClient, FinanceApiClient, PromotionApiClient, PricingApiClient, UnitsApiClient e PrintApiClient.
 */
import { http } from '@/api/http';
import type {
  AppliedPromotionDTO, CashMovementRequest, ClientDTO, ClientPriceListDTO, CloseSessionRequest, DocumentPrintStatusDTO,
  InitiateMobilePaymentRequest, InvoiceDTO, MobilePaymentAvailabilityDTO, MobilePaymentResponse, MobilePaymentStatusResponse,
  OpenSessionRequest, PageResponse, POSCatalogItemDTO, POSCheckoutRequest, PosOwnSalesDTO, PosPaymentRequest, POSReturnRequest,
  POSReturnResultDTO, POSSalesSummaryDTO, PosSalePaymentSummaryDTO, PosSessionSummaryDTO, PosZReportDTO, ProductDTO,
  QuotationDTO, ReprintAuthorizationRequest, ResolvedPriceDTO, SensitiveDocumentType, ShiftHandoverRequest,
  ShiftReconciliationDTO, StoreVoucherDTO, TillMovementDTO, TillSessionDTO, PosPaymentAccountDTO, UnitBarcodeItemDTO,
  WarehouseDTO,
  Request as DiscountAuthorizationRequest, Response as DiscountAuthorizationResponse,
} from '@/contracts/generated';

export type { DiscountAuthorizationResponse };

export const posApi = {
  // ── POSApiClient ──────────────────────────────────────────────────────────
  /** Sessão aberta do operador, ou null (servidor responde 204). */
  getActiveSession: async (operator: string, companyId: number) =>
    (await http.get<TillSessionDTO | undefined>('/api/pos/sessions/active', { query: { operator, companyId } })) ?? null,
  openSession: (req: OpenSessionRequest) => http.post<TillSessionDTO>('/api/pos/sessions/open', req),
  closeSession: (sessionId: number, req: CloseSessionRequest) => http.post<TillSessionDTO>(`/api/pos/sessions/${sessionId}/close`, req),
  addCashMovement: (sessionId: number, req: CashMovementRequest) =>
    http.post<TillMovementDTO>(`/api/pos/sessions/${sessionId}/movements`, req),
  checkout: (req: POSCheckoutRequest) => http.post<InvoiceDTO>('/api/pos/checkout', req),
  returnSale: (req: POSReturnRequest) => http.post<POSReturnResultDTO>('/api/pos/returns', req),
  getVoucher: (code: string, companyId: number) =>
    http.get<StoreVoucherDTO | undefined>(`/api/pos/vouchers/${encodeURIComponent(code.trim().toUpperCase())}`, { query: { companyId } }),
  renderVoucher: (voucherId: number) => http.getBlob(`/api/print/pos-voucher/${voucherId}`),
  registerLatePayment: (invoiceId: number, req: PosPaymentRequest) => http.post(`/api/pos/invoices/${invoiceId}/late-payment`, req),
  getSalePaymentSummaries: (invoiceIds: number[]) =>
    invoiceIds.length === 0 ? Promise.resolve([] as PosSalePaymentSummaryDTO[])
      : http.get<PosSalePaymentSummaryDTO[]>('/api/pos/sales/payments', { query: { invoiceIds: invoiceIds.join(',') } }),
  renderReceipt: (invoiceId: number) => http.getBlob(`/api/print/receipt/${invoiceId}`),
  renderZReport: (sessionId: number) => http.getBlob(`/api/print/pos-z-report/${sessionId}`),
  getZReport: (sessionId: number) => http.get<PosZReportDTO>(`/api/pos/sessions/${sessionId}/z-report`),
  /** The current user's own sales since the till was opened; the Z report counts the whole till. */
  getOwnSales: (sessionId: number) => http.get<PosOwnSalesDTO>(`/api/pos/sessions/${sessionId}/own-sales`),
  getSessionsHistory: (companyId: number) => http.get<PosSessionSummaryDTO[]>('/api/pos/sessions/history', { query: { companyId } }),
  initiateMobilePayment: (req: InitiateMobilePaymentRequest) => http.post<MobilePaymentResponse>('/api/pos/mobile-payment/initiate', req),
  getMobilePaymentStatus: (transactionId: string, companyId: number | null) =>
    http.get<MobilePaymentStatusResponse>(`/api/pos/mobile-payment/${encodeURIComponent(transactionId)}/status`, { query: { companyId } }),
  authorizeDiscount: (req: DiscountAuthorizationRequest) =>
    http.post<DiscountAuthorizationResponse>('/api/pos/discount-authorization', req),
  getMobilePaymentAvailability: () => http.get<MobilePaymentAvailabilityDTO>('/api/pos/mobile-payment/availability'),
  simulateCompleteMobilePayment: (transactionId: string, companyId: number | null, approve: boolean) =>
    http.post<MobilePaymentStatusResponse>(`/api/pos/mobile-payment/${encodeURIComponent(transactionId)}/simulate-complete`, undefined,
      { query: { approve, companyId } }),
  performShiftHandover: (sessionId: number, req: ShiftHandoverRequest) =>
    http.post<ShiftReconciliationDTO>(`/api/pos/sessions/${sessionId}/shift-handover`, req),
  getShiftReconciliations: (sessionId: number) => http.get<ShiftReconciliationDTO[]>(`/api/pos/sessions/${sessionId}/shift-reconciliations`),

  // ── Catálogo, clientes, cotações, vendas (ComercialApiClient) ───────────
  getPOSCatalogPage: (query: string, availableOnly: boolean, warehouseId: number | null, page: number, size: number) =>
    http.get<PageResponse<POSCatalogItemDTO>>('/api/comercial/products/pos-catalog/page',
      { query: { query: query ?? '', availableOnly, warehouseId, page, size } }),
  findPOSCatalogItemByBarcode: async (barcode: string, warehouseId: number | null) =>
    (await http.get<POSCatalogItemDTO | undefined>('/api/comercial/products/pos-catalog/by-barcode', { query: { barcode, warehouseId } })) ?? null,
  getAllProducts: () => http.get<ProductDTO[]>('/api/comercial/products'),
  getAllClients: () => http.get<ClientDTO[]>('/api/comercial/clients'),
  getOpenQuotationsByCompany: (companyId: number) => http.get<QuotationDTO[]>('/api/comercial/quotations/open', { query: { companyId } }),
  getQuotationById: (id: number) => http.get<QuotationDTO>(`/api/comercial/quotations/${id}`),
  getPOSSalesPage: (companyId: number, page: number, size: number, from: string | null, to: string | null) =>
    http.get<PageResponse<InvoiceDTO>>('/api/comercial/pos-sales/page', { query: { companyId, page, size, from, to } }),
  getPOSSalesSummary: (companyId: number, from: string | null, to: string | null) =>
    http.get<POSSalesSummaryDTO>('/api/comercial/pos-sales/summary', { query: { companyId, from, to } }),

  // ── Armazéns e contas (InventoryApiClient / FinanceApiClient) ──────────
  getSalesWarehousesByCompany: (companyId: number) => http.get<WarehouseDTO[]>('/api/inventory/warehouses/sales', { query: { companyId } }),
  // Name and type only, for every sales role: the balances stay in Finanças (management).
  getAllAccounts: () => http.get<PosPaymentAccountDTO[]>('/api/pos/payment-accounts'),

  // ── Promoções, preços por sector e unidades ─────────────────────────────
  bestPromotion: async (companyId: number, productId: number, categoryId: number | null | undefined, quantity: number) =>
    (await http.get<AppliedPromotionDTO | undefined>('/api/promotions/best',
      { query: { companyId, productId, quantity, categoryId: categoryId ?? undefined } })) ?? null,
  clientAssignment: (companyId: number, clientId: number) =>
    http.get<ClientPriceListDTO | undefined>(`/api/pricing/clients/${clientId}`, { query: { companyId } }),
  resolvePrice: (companyId: number, clientId: number | null, productId: number, quantity: number) =>
    http.get<ResolvedPriceDTO>('/api/pricing/resolve', { query: { companyId, clientId, productId, quantity } }),
  findUnitByBarcode: async (companyId: number, barcode: string, warehouseId: number | null) =>
    (await http.get<UnitBarcodeItemDTO | undefined>('/api/units/barcode', { query: { companyId, barcode, warehouseId } })) ?? null,

  // ── Impressão sensível (PrintApiClient) ─────────────────────────────────
  getPrintStatus: (type: SensitiveDocumentType, documentId: number) =>
    http.get<DocumentPrintStatusDTO>(`/api/print/status/${type}/${documentId}`),
  reprint: (type: SensitiveDocumentType, documentId: number, req: ReprintAuthorizationRequest) =>
    http.postForBlob(`/api/print/${type}/${documentId}/reprint`, req),
};
