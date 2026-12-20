/** Espelha desktop/client/ButcheryApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  BreakdownTemplateDTO, CancelBreakdownRequest, CarcassBreakdownDTO, PostBreakdownRequest, SaveBreakdownTemplateRequest,
} from '@/contracts/generated';

export const sectorButcheryApi = {
  templates: () => http.get<BreakdownTemplateDTO[]>('/api/butchery/templates', { query: { companyId: companyId() } }),
  saveTemplate: (req: SaveBreakdownTemplateRequest) => http.put<BreakdownTemplateDTO>('/api/butchery/templates', req),
  breakdowns: (days: number) => http.get<CarcassBreakdownDTO[]>('/api/butchery/breakdowns', { query: { companyId: companyId(), days } }),
  post: (req: PostBreakdownRequest) => http.post<CarcassBreakdownDTO>('/api/butchery/breakdowns', req),
  cancel: (id: number, reason: string) =>
    http.post<CarcassBreakdownDTO>(`/api/butchery/breakdowns/${id}/cancel`, { companyId: companyId(), reason } satisfies CancelBreakdownRequest),
};
