/** Espelha desktop/client/StockTransferApiClient.java */
import { http } from '@/api/http';
import type {
  CreateStockTransferRequest, InventoryReceiveStockTransferRequestReceiveLine, OrderDTO, ReceiveStockTransferRequest,
  StockTransferDTO, UpdateStockTransferRequest,
} from '@/contracts/generated';

const BASE = '/api/inventory/transfers';
export const stockTransfersApi = {
  findByCompany: (companyId: number) => http.get<StockTransferDTO[]>(BASE, { query: { companyId } }),
  findById: (id: number) => http.get<StockTransferDTO>(`${BASE}/${id}`),
  create: (req: CreateStockTransferRequest) => http.post<StockTransferDTO>(BASE, req),
  update: (id: number, req: UpdateStockTransferRequest) => http.put<StockTransferDTO>(`${BASE}/${id}`, req),
  submit: (id: number) => http.post<StockTransferDTO>(`${BASE}/${id}/submit`),
  approve: (id: number) => http.post<StockTransferDTO>(`${BASE}/${id}/approve`),
  reject: (id: number, rejectionReason: string) => http.post<StockTransferDTO>(`${BASE}/${id}/reject`, { rejectionReason }),
  cancel: (id: number) => http.post<StockTransferDTO>(`${BASE}/${id}/cancel`),
  receive: (id: number, notes: string | null, lines: InventoryReceiveStockTransferRequestReceiveLine[] = []) =>
    http.post<StockTransferDTO>(`${BASE}/${id}/receive`, { notes, lines, idempotencyKey: `RECV-${crypto.randomUUID()}` } satisfies ReceiveStockTransferRequest),
  findInTransit: (companyId: number, destinationWarehouseId?: number | null) =>
    http.get<StockTransferDTO[]>(`${BASE}/in-transit`, { query: { companyId, destinationWarehouseId } }),
  recordOrder: (transferId: number) => http.post<OrderDTO>(`${BASE}/${transferId}/order`),
  completeSeparation: (id: number) => http.post<StockTransferDTO>(`${BASE}/${id}/complete-separation`),
  renderTransfer: (transferId: number) => http.getBlob(`/api/print/stock-transfer/${transferId}`),
  renderPickingSheet: (transferId: number) => http.getBlob(`/api/print/stock-transfer/${transferId}/picking`),
};
