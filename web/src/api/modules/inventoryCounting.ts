/** Espelha desktop/client/InventoryPhysicalCountingApiClient.java */
import { http } from '@/api/http';
import type { CreateInventorySessionRequest, InventoryClosePreviewDTO, InventorySessionDTO, UpdateInventoryItemCountRequest } from '@/contracts/generated';

const BASE = '/api/inventory/physical-counting';
export const inventoryCountingApi = {
  listSessions: () => http.get<InventorySessionDTO[]>(BASE),
  getSessionById: (id: number) => http.get<InventorySessionDTO>(`${BASE}/${id}`),
  createSession: (req: CreateInventorySessionRequest) => http.post<InventorySessionDTO>(BASE, req),
  startCounting: (id: number) => http.post<InventorySessionDTO>(`${BASE}/${id}/start`),
  recordCount: (id: number, req: UpdateInventoryItemCountRequest) => http.post<InventorySessionDTO>(`${BASE}/${id}/count`, req),
  closeAndAdjustStock: (id: number) => http.post<InventorySessionDTO>(`${BASE}/${id}/close`),
  cancelSession: (id: number) => http.post<InventorySessionDTO>(`${BASE}/${id}/cancel`),
  closePreview: (id: number) => http.get<InventoryClosePreviewDTO>(`${BASE}/${id}/close-preview`),
  renderPdf: (id: number) => http.getBlob(`${BASE}/${id}/pdf`),
};
