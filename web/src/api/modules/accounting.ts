/** Espelha desktop/client/AccountingApiClient.java */
import { http } from '@/api/http';
import type {
  AccountDTO, AccountingPeriodDTO, BalanceSheetDTO, BudgetAlertDTO, BudgetDTO, BudgetVarianceDTO, CopyBudgetRequest,
  CostCenterDTO, CostCenterResultDTO, CreateJournalEntryRequest, IncomeStatementDTO, InventoryAdjustmentDTO,
  JournalEntryDTO, LedgerDTO, PageResponse, ReopenAccountingPeriodRequest, SaveAccountRequest, SaveBudgetRequest,
  SaveCostCenterRequest, TrialBalanceDTO,
} from '@/contracts/generated';

const COST_CENTERS = '/api/accounting/cost-centers';
const BUDGETS = '/api/accounting/budgets';

export const accountingApi = {
  getAccounts: () => http.get<AccountDTO[]>('/api/accounting/accounts'),
  createAccount: (req: SaveAccountRequest) => http.post<AccountDTO>('/api/accounting/accounts', req),
  /** Devolve quantas contas foram criadas (0 = já existia plano). */
  seedChart: async () => {
    const r = await http.post<{ created?: number } | null>('/api/accounting/accounts/seed');
    return typeof r?.created === 'number' ? r.created : 0;
  },
  getJournal: (page: number, size: number) =>
    http.get<PageResponse<JournalEntryDTO>>('/api/accounting/journal', { query: { page, size } }),
  createEntry: (req: CreateJournalEntryRequest) => http.post<JournalEntryDTO>('/api/accounting/journal', req),
  getTrialBalance: (from: string, to: string) => http.get<TrialBalanceDTO>('/api/accounting/trial-balance', { query: { from, to } }),
  getLedger: (accountCode: string, from: string, to: string) =>
    http.get<LedgerDTO>(`/api/accounting/ledger/${encodeURIComponent(accountCode)}`, { query: { from, to } }),
  getIncomeStatement: (from: string, to: string) =>
    http.get<IncomeStatementDTO>('/api/accounting/income-statement', { query: { from, to } }),
  getCostCenterResult: (from: string, to: string) =>
    http.get<CostCenterResultDTO>('/api/accounting/cost-center-result', { query: { from, to } }),
  adjustInventory: () => http.post<InventoryAdjustmentDTO>('/api/accounting/inventory-adjustment'),

  listCostCenters: () => http.get<CostCenterDTO[]>(COST_CENTERS),
  createCostCenter: (req: SaveCostCenterRequest) => http.post<CostCenterDTO>(COST_CENTERS, req),
  updateCostCenter: (id: number, req: SaveCostCenterRequest) => http.put<CostCenterDTO>(`${COST_CENTERS}/${id}`, req),
  setDefaultCostCenter: (id: number) => http.put<CostCenterDTO>(`${COST_CENTERS}/${id}/default`),
  deleteCostCenter: (id: number) => http.delete(`${COST_CENTERS}/${id}`),

  getBudget: (year: number) => http.get<BudgetDTO>(BUDGETS, { query: { year } }),
  saveBudget: (req: SaveBudgetRequest) => http.put<BudgetDTO>(BUDGETS, req),
  copyBudgetFromPreviousYear: (req: CopyBudgetRequest) => http.post<BudgetDTO>(`${BUDGETS}/copy-previous-year`, req),
  getBudgetVariance: (year: number, month: number, cumulative: boolean, costCenterId?: number | null) =>
    http.get<BudgetVarianceDTO>(`${BUDGETS}/variance`, { query: { year, month, cumulative, costCenterId: costCenterId ?? undefined } }),
  getBudgetAlerts: (year: number) => http.get<BudgetAlertDTO[]>(`${BUDGETS}/alerts`, { query: { year } }),

  getBalanceSheet: (asOf: string) => http.get<BalanceSheetDTO>('/api/accounting/balance-sheet', { query: { asOf } }),
  getPeriods: () => http.get<AccountingPeriodDTO[]>('/api/accounting/periods'),
  closePeriod: (year: number, month: number) => http.post<AccountingPeriodDTO>(`/api/accounting/periods/${year}/${month}/close`),
  reopenPeriod: (year: number, month: number, reason: string) => {
    const body: ReopenAccountingPeriodRequest = { reason };
    return http.post<AccountingPeriodDTO>(`/api/accounting/periods/${year}/${month}/reopen`, body);
  },
};
