/** Espelha desktop/client/PerformanceApiClient.java */
import { http } from '@/api/http';
import type {
  AdjustBonusRequest, ApproveBonusRequest, BonusStatus, BusinessUnitDTO, CreateSalesGoalRequest, EmployeeRankingDTO,
  GoalPeriod, GoalStatus, SalesGoalBonusDTO, SalesGoalDTO, SalesGoalProgressDTO,
} from '@/contracts/generated';

type Id = number | null | undefined;

export const performanceApi = {
  getGoals: (companyId: Id, status?: GoalStatus | null, period?: GoalPeriod | null) =>
    http.get<SalesGoalDTO[]>('/api/performance/goals', { query: { companyId, status, period } }),
  getGoal: (id: number) => http.get<SalesGoalDTO>(`/api/performance/goals/${id}`),
  createGoal: (req: CreateSalesGoalRequest) => http.post<SalesGoalDTO>('/api/performance/goals', req),
  cancelGoal: (id: number) => http.delete(`/api/performance/goals/${id}`),
  getGoalProgress: (id: number) => http.get<SalesGoalProgressDTO>(`/api/performance/goals/${id}/progress`),
  getActiveGoalsSummary: (companyId: Id) =>
    http.get<SalesGoalProgressDTO[]>('/api/performance/goals/active-summary', { query: { companyId } }),
  getRanking: (companyId: Id, from?: string, to?: string) =>
    http.get<EmployeeRankingDTO[]>('/api/performance/ranking', { query: { companyId, from, to } }),
  getBonuses: (companyId: Id, status?: BonusStatus | null) =>
    http.get<SalesGoalBonusDTO[]>('/api/performance/bonuses', { query: { companyId, status } }),
  approveBonus: (id: number, req: ApproveBonusRequest) =>
    http.post<SalesGoalBonusDTO>(`/api/performance/bonuses/${id}/approve`, req),
  adjustBonus: (id: number, req: AdjustBonusRequest) =>
    http.post<SalesGoalBonusDTO>(`/api/performance/bonuses/${id}/adjust`, req),
  integrateBonusWithPayroll: (id: number, year: number, month: number) =>
    http.post<SalesGoalBonusDTO>(`/api/performance/bonuses/${id}/integrate-payroll`, undefined, { query: { year, month } }),
  printReport: (companyId: Id, from?: string, to?: string) =>
    http.getBlob('/api/print/performance-report', 'application/pdf', { query: { companyId, from, to } }),
  /** Como no desktop: falha silenciosa devolve lista vazia. */
  getActiveBusinessUnits: (companyId: Id) =>
    http.get<BusinessUnitDTO[]>('/api/business-units/active', { query: { companyId } }).catch(() => [] as BusinessUnitDTO[]),
};
