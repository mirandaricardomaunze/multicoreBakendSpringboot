/** Espelha desktop/client/PurchaseApiClient.java */
import { http } from '@/api/http';
import type {
  BusinessUnitDTO, CreateBusinessUnitRequest, CreateLandedCostRequest, CreatePurchaseOrderRequest, CreatePurchaseRequest,
  CreateSupplierRequest, CreateSupplierReturnRequest, GoodsReceiptDiscrepancyDTO, LandedCostDocumentDTO, LandedCostPreviewDTO,
  PayableDTO, PayablesAgingDTO, PurchaseDTO, PurchaseOrderDTO, ReceivePurchaseOrderRequest, ReorderSuggestionDTO,
  ResolveDiscrepancyRequest, SupplierDTO, SupplierReturnDTO, UpdateBusinessUnitRequest, UpdatePurchaseOrderRequest,
} from '@/contracts/generated';

export const purchasesApi = {
  getPurchasesByCompany: (companyId: number) => http.get<PurchaseDTO[]>('/api/purchases', { query: { companyId } }),
  createPurchase: (req: CreatePurchaseRequest) => http.post<PurchaseDTO>('/api/purchases', req),

  getSuppliersByCompany: (companyId: number) => http.get<SupplierDTO[]>('/api/purchases/suppliers', { query: { companyId } }),
  createSupplier: (req: CreateSupplierRequest) => http.post<SupplierDTO>('/api/purchases/suppliers', req),
  updateSupplier: (id: number, req: CreateSupplierRequest) => http.put<SupplierDTO>(`/api/purchases/suppliers/${id}`, req),
  setSupplierActive: (id: number, companyId: number, value: boolean) =>
    http.patch<SupplierDTO>(`/api/purchases/suppliers/${id}/active`, undefined, { query: { companyId, value } }),

  findPayablesByCompany: (companyId: number) => http.get<PayableDTO[]>('/api/purchases/payables', { query: { companyId } }),
  getPayablesAging: () => http.get<PayablesAgingDTO>('/api/purchases/payables/aging'),

  listDiscrepancies: (openOnly: boolean, from: string, to: string) =>
    openOnly
      ? http.get<GoodsReceiptDiscrepancyDTO[]>('/api/purchases/discrepancies/open')
      : http.get<GoodsReceiptDiscrepancyDTO[]>('/api/purchases/discrepancies', { query: { from, to } }),
  resolveDiscrepancy: (id: number, resolutionNotes: string) =>
    http.post<GoodsReceiptDiscrepancyDTO>(`/api/purchases/discrepancies/${id}/resolve`, { resolutionNotes } satisfies ResolveDiscrepancyRequest),
  listSupplierReturns: (companyId: number) => http.get<SupplierReturnDTO[]>('/api/purchases/returns', { query: { companyId } }),

  registerSupplierPayment: (id: number, amount: number, financeAccountId: number, reference?: string | null, exchangeRate?: number | null) =>
    http.post<PurchaseDTO>(`/api/purchases/${id}/pay`, undefined, {
      query: { amount, financeAccountId, reference: reference?.trim() || undefined, exchangeRate: exchangeRate ?? undefined },
    }),
  registerSupplierReturn: (purchaseId: number, req: CreateSupplierReturnRequest) =>
    http.post<SupplierReturnDTO>(`/api/purchases/${purchaseId}/returns`, req),
  registerSupplierRefund: (purchaseId: number, amount: number, financeAccountId: number, reference?: string | null) =>
    http.post<PurchaseDTO>(`/api/purchases/${purchaseId}/supplier-refund`, undefined, {
      query: { amount, financeAccountId, reference: reference?.trim() || undefined },
    }),

  previewLandedCost: (req: CreateLandedCostRequest) => http.post<LandedCostPreviewDTO>('/api/purchases/landed-costs/preview', req),
  confirmLandedCost: (req: CreateLandedCostRequest) => http.post<LandedCostDocumentDTO>('/api/purchases/landed-costs', req),

  findOrdersByCompany: (companyId: number) => http.get<PurchaseOrderDTO[]>('/api/purchases/orders', { query: { companyId } }),
  createOrder: (req: CreatePurchaseOrderRequest) => http.post<PurchaseOrderDTO>('/api/purchases/orders', req),
  updateOrder: (id: number, req: UpdatePurchaseOrderRequest) => http.put<PurchaseOrderDTO>(`/api/purchases/orders/${id}`, req),
  receiveOrder: (id: number) => http.post<PurchaseOrderDTO>(`/api/purchases/orders/${id}/receive`),
  receivePartial: (id: number, req: ReceivePurchaseOrderRequest) => http.post<PurchaseOrderDTO>(`/api/purchases/orders/${id}/receive-partial`, req),
  cancelOrder: (id: number, reason: string) => http.post<PurchaseOrderDTO>(`/api/purchases/orders/${id}/cancel`, undefined, { query: { reason } }),

  suggestions: (companyId: number) => http.get<ReorderSuggestionDTO[]>('/api/purchases/reorder-suggestions', { query: { companyId } }),

  getBusinessUnitsByCompany: (companyId: number) => http.get<BusinessUnitDTO[]>('/api/business-units', { query: { companyId } }),
  getActiveBusinessUnits: (companyId: number) => http.get<BusinessUnitDTO[]>('/api/business-units/active', { query: { companyId } }),
  createBusinessUnit: (req: CreateBusinessUnitRequest) => http.post<BusinessUnitDTO>('/api/business-units', req),
  updateBusinessUnit: (id: number, req: UpdateBusinessUnitRequest) => http.put<BusinessUnitDTO>(`/api/business-units/${id}`, req),
  toggleActiveBusinessUnit: (id: number) => http.post(`/api/business-units/${id}/toggle-active`),
};
