/** Espelha desktop/client/BankReconciliationApiClient.java */
import { http } from '@/api/http';
import type {
  BankReconciliationSummaryDTO, BankStatementDTO, BankStatementItemDTO, CloseBankStatementRequest,
  CreateBankExpenseAndMatchRequest, ImportBankStatementRequest, ManualReconciliationRequest,
} from '@/contracts/generated';

const BASE = '/api/finance/reconciliation';

export const bankReconciliationApi = {
  getStatements: (accountId?: number | null) =>
    http.get<BankStatementDTO[]>(`${BASE}/statements`, { query: { accountId: accountId ?? undefined } }),
  getStatement: (statementId: number) => http.get<BankStatementDTO>(`${BASE}/statements/${statementId}`),
  getItems: (statementId: number) => http.get<BankStatementItemDTO[]>(`${BASE}/statements/${statementId}/items`),
  getSummary: (treasuryAccountId: number) =>
    http.get<BankReconciliationSummaryDTO>(`${BASE}/summary`, { query: { accountId: treasuryAccountId } }),
  importStatement: (req: ImportBankStatementRequest) => http.post<BankStatementDTO>(`${BASE}/statements/import`, req),
  autoMatch: (statementId: number) => http.post<Record<string, unknown>>(`${BASE}/statements/${statementId}/auto-match`),
  manualMatch: (req: ManualReconciliationRequest) => http.post<BankStatementItemDTO>(`${BASE}/items/match`, req),
  unmatch: (itemId: number) => http.post<BankStatementItemDTO>(`${BASE}/items/${itemId}/unmatch`),
  createExpenseAndMatch: (req: CreateBankExpenseAndMatchRequest) => http.post<BankStatementItemDTO>(`${BASE}/items/expense`, req),
  closeStatement: (statementId: number, justification: string | null) => {
    const body: CloseBankStatementRequest = { justification };
    return http.post<BankStatementDTO>(`${BASE}/statements/${statementId}/close`, body);
  },
  downloadReportPdf: (statementId: number) => http.getBlob(`${BASE}/statements/${statementId}/pdf`),
};
