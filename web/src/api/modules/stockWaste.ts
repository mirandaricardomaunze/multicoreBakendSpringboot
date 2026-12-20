/** Espelha desktop/client/StockWasteApiClient.java */
import { http } from '@/api/http';
import type { ApproveWasteRequest, CreateStockWasteRequest, ExpiringBatchAlertDTO, StockWasteDTO, WasteStatus, WasteSummaryDTO } from '@/contracts/generated';

export const stockWasteApi = {
  findByCompany: (companyId: number, status?: WasteStatus | null) =>
    http.get<StockWasteDTO[]>('/api/inventory/waste', { query: { companyId, status: status ?? undefined } }),
  register: (req: CreateStockWasteRequest) => http.post<StockWasteDTO>('/api/inventory/waste', req),
  approve: (id: number, approved: boolean, notes: string | null) =>
    http.post<StockWasteDTO>(`/api/inventory/waste/${id}/approve`, { approved, notes } satisfies ApproveWasteRequest),
  getExpiringRadar: (companyId: number, days: number) =>
    http.get<ExpiringBatchAlertDTO[]>('/api/inventory/waste/radar', { query: { companyId, days } }),
  getSummary: (companyId: number, start: string, end: string) =>
    http.get<WasteSummaryDTO>('/api/inventory/waste/summary', { query: { companyId, start, end } }),
  renderReportPdf: (companyId: number, start?: string, end?: string) =>
    http.getBlob('/api/inventory/waste/report/pdf', 'application/pdf', { query: { companyId, start, end } }),
};
