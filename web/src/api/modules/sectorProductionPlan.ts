/** Espelha desktop/client/ProductionPlanApiClient.java (Plano de Produção). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  ClosePlanRequest, MaterialRequirementDTO, ProductionPlanDTO, ProductionRunDTO, ProductionSuggestionDTO, RecordRunRequest,
  SaveProductionPlanRequest,
} from '@/contracts/generated';

export const sectorProductionPlanApi = {
  day: (warehouseId: number, date: string) =>
    http.get<ProductionPlanDTO>('/api/production-plans/day', { query: { companyId: companyId(), warehouseId, date } }),
  suggestions: (date: string) =>
    http.get<ProductionSuggestionDTO[]>('/api/production-plans/suggestions', { query: { companyId: companyId(), date } }),
  save: (req: SaveProductionPlanRequest) => http.put<ProductionPlanDTO>('/api/production-plans', req),
  requirements: (planId: number) =>
    http.get<MaterialRequirementDTO[]>(`/api/production-plans/${planId}/requirements`, { query: { companyId: companyId() } }),
  recordRun: (req: RecordRunRequest) => http.post<ProductionRunDTO>('/api/production-plans/runs', req),
  close: (planId: number, req: ClosePlanRequest) => http.post<ProductionPlanDTO>(`/api/production-plans/${planId}/close`, req),
};
