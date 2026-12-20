/** Espelha desktop/client/CommercialOrderApiClient.java (+ convertOrderToTransfer de CommercialDeliveryGuideApiClient). */
import { http } from '@/api/http';
import type {
  ApprovalActionDTO, CancelReasonRequest, CompleteOrderPickingRequest, ConvertOrderToTransferRequest, CreateFulfillmentOrderRequest,
  CreateOrderRequest, InvoiceDTO, OrderActionRequest, OrderDTO, OrderEventDTO, OrderPickingDetailsDTO, PageResponse,
  ReprintAuthorizationRequest, StockTransferDTO, UpdateOrderRequest,
} from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

/** Nome do posto (CustomerOrderFulfillmentActions.terminalName no desktop). */
export const WEB_TERMINAL = 'POSTO-WEB';
const action = (): OrderActionRequest => ({ reason: null, terminalName: WEB_TERMINAL });

export const comercialOrdersApi = {
  getOrdersByCompany: () => http.get<OrderDTO[]>('/api/comercial/orders', { query: { companyId: activeCompanyId() } }),
  getOrdersPage: (page: number, size: number) =>
    http.get<PageResponse<OrderDTO>>('/api/comercial/orders/page', { query: { companyId: activeCompanyId(), page, size } }),
  getPendingOrdersByCompany: () => http.get<OrderDTO[]>('/api/comercial/orders/pending', { query: { companyId: activeCompanyId() } }),
  searchPendingOrders: (query: string) => http.get<OrderDTO[]>('/api/comercial/orders/pending/search', { query: { query } }),
  searchCancellableOrders: (query: string) =>
    http.get<OrderDTO[]>(`/api/comercial/orders/cancellable/search?query=${encodeURIComponent(query)}`),
  getOrderById: (id: number) => http.get<OrderDTO>(`/api/comercial/orders/${id}`),
  createOrder: (req: CreateOrderRequest) => http.post<OrderDTO>('/api/comercial/orders', req),
  updateOrder: (id: number, req: UpdateOrderRequest) => http.put<OrderDTO>(`/api/comercial/orders/${id}`, req),
  submitFulfillmentOrder: (order: CreateOrderRequest, idempotencyKey: string) => {
    const body: CreateFulfillmentOrderRequest = { idempotencyKey, order, terminalName: WEB_TERMINAL };
    return http.post<OrderDTO>('/api/comercial/orders/fulfillment', body);
  },
  printPicking: (id: number) => http.postForBlob(`/api/comercial/orders/${id}/picking-print`, action()),
  reprintPicking: (id: number, req: ReprintAuthorizationRequest) => http.postForBlob(`/api/comercial/orders/${id}/picking-reprint`, req),
  getOrderPickingDetails: (id: number) => http.get<OrderPickingDetailsDTO>(`/api/comercial/orders/${id}/picking-details`),
  printPickingA4: (id: number) => http.postForBlob(`/api/comercial/orders/${id}/picking-sheet-a4`, action()),
  printSeparationAdjustment: (id: number) => http.getBlob(`/api/comercial/orders/${id}/separation-adjustment-sheet`),
  confirmOrderPicking: (id: number, req: CompleteOrderPickingRequest) => http.post<OrderDTO>(`/api/comercial/orders/${id}/picking-confirm`, req),
  completeSeparation: (id: number) => http.post<OrderDTO>(`/api/comercial/orders/${id}/separate`, action()),
  billFulfillmentOrder: (id: number) => http.post<InvoiceDTO>(`/api/comercial/orders/${id}/fulfillment-bill`, action()),
  getOrderEvents: (id: number) => http.get<OrderEventDTO[]>(`/api/comercial/orders/${id}/events`),
  billOrder: (id: number) => http.post<InvoiceDTO>(`/api/comercial/orders/${id}/bill`),
  cancelOrder: (id: number, reason: string) => http.post(`/api/comercial/orders/${id}/cancel`, { reason } satisfies CancelReasonRequest),
  approveOrder: (id: number, comments: string) =>
    http.post<OrderDTO>(`/api/comercial/orders/${id}/approve`, { comments } satisfies ApprovalActionDTO),
  rejectOrder: (id: number, reason: string) => http.post<OrderDTO>(`/api/comercial/orders/${id}/reject`, { reason } satisfies CancelReasonRequest),
  // CommercialDeliveryGuideApiClient.convertOrderToTransfer
  convertOrderToTransfer: (id: number, req: ConvertOrderToTransferRequest) =>
    http.post<StockTransferDTO>(`/api/comercial/orders/${id}/transfer`, req),
  // CommercialInvoiceApiClient.renderOrder / renderGuide
  renderOrder: (id: number) => http.getBlob(`/api/print/order/${id}`),
};
