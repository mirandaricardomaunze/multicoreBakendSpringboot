/** Espelha desktop/client/AssetApiClient.java (+ PrintApiClient.renderAssetDepreciationMap). */
import { http } from '@/api/http';
import type { AssetDTO, CreateAssetRequest, DepreciationScheduleDTO } from '@/contracts/generated';

export const assetsApi = {
  listAssets: () => http.get<AssetDTO[]>('/api/assets'),
  getAsset: (id: number) => http.get<AssetDTO>(`/api/assets/${id}`),
  createAsset: (req: CreateAssetRequest) => http.post<AssetDTO>('/api/assets', req),
  runMonthlyDepreciation: (year: number, month: number) =>
    http.post<DepreciationScheduleDTO[]>('/api/assets/depreciate', undefined, { query: { year, month } }),
  getDepreciationHistory: (id: number) => http.get<DepreciationScheduleDTO[]>(`/api/assets/${id}/depreciations`),
  /** PrintApiClient.renderAssetDepreciationMap — Mapa de amortizações (Mod. 22). */
  renderAssetDepreciationMap: (companyId: number, fiscalYear?: number | null) =>
    http.getBlob('/api/print/asset-depreciation-map', 'application/pdf', { query: { companyId, fiscalYear: fiscalYear ?? undefined } }),
};
