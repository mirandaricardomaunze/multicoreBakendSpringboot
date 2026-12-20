/** Espelha desktop/client/BulkStockApiClient.java (separador "Granel" do stock). */
import { http } from '@/api/http';
import type { BulkMeasurementDTO, BulkMeasurementRequest, BulkStockSettingDTO, ReviewBulkMeasurementRequest, SaveBulkStockSettingRequest } from '@/contracts/generated';

export const stockBulkApi = {
  settings: (companyId: number) => http.get<BulkStockSettingDTO[]>('/api/bulk-stock/settings', { query: { companyId } }),
  saveSetting: (companyId: number, productId: number, tolerancePercent: number | null) =>
    http.put<BulkStockSettingDTO[]>('/api/bulk-stock/settings', { companyId, productId, tolerancePercent } satisfies SaveBulkStockSettingRequest),
  measurements: (companyId: number) => http.get<BulkMeasurementDTO[]>('/api/bulk-stock/measurements', { query: { companyId } }),
  preview: (req: BulkMeasurementRequest) => http.post<BulkMeasurementDTO>('/api/bulk-stock/measurements/preview', req),
  record: (req: BulkMeasurementRequest) => http.post<BulkMeasurementDTO>('/api/bulk-stock/measurements', req),
  approve: (companyId: number, id: number) =>
    http.post<BulkMeasurementDTO>(`/api/bulk-stock/measurements/${id}/approve`, { companyId, reason: null } satisfies ReviewBulkMeasurementRequest),
  reject: (companyId: number, id: number, reason: string) =>
    http.post<BulkMeasurementDTO>(`/api/bulk-stock/measurements/${id}/reject`, { companyId, reason } satisfies ReviewBulkMeasurementRequest),
};
