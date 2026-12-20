/** Espelha desktop/client/ExpiryApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  ApplyMarkdownsResultDTO, ExpiryBoardDTO, ExpiryLotDTO, MarkdownRequest, MarkdownRuleDTO, SaveMarkdownRuleRequest, StockWasteDTO,
  WriteOffExpiredRequest,
} from '@/contracts/generated';

export const sectorExpiryApi = {
  board: (days: number) => http.get<ExpiryBoardDTO>('/api/expiry/board', { query: { companyId: companyId(), days } }),
  rules: () => http.get<MarkdownRuleDTO[]>('/api/expiry/rules', { query: { companyId: companyId() } }),
  saveRule: (req: SaveMarkdownRuleRequest) => http.put<MarkdownRuleDTO>('/api/expiry/rules', req),
  markdown: (batchId: number, percent: number) =>
    http.post<ExpiryLotDTO>('/api/expiry/markdowns', { companyId: companyId(), batchId, percent } satisfies MarkdownRequest),
  applyRules: () => http.post<ApplyMarkdownsResultDTO>('/api/expiry/markdowns/apply-rules', undefined, { query: { companyId: companyId() } }),
  writeOff: (req: WriteOffExpiredRequest) => http.post<StockWasteDTO>('/api/expiry/write-offs', req),
};
