/** Espelha desktop/client/ProjectsApiClient.java (Obras / projectos de cliente). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { CustomerProjectDTO, ProjectStatementDTO, SaveCustomerProjectRequest } from '@/contracts/generated';

export const sectorProjectsApi = {
  list: (clientId?: number | null) =>
    http.get<CustomerProjectDTO[]>('/api/projects', { query: { companyId: companyId(), clientId: clientId ?? undefined } }),
  save: (req: SaveCustomerProjectRequest) => http.put<CustomerProjectDTO>('/api/projects', req),
  attach: (projectId: number, orderId: number) =>
    http.put<CustomerProjectDTO>(`/api/projects/${projectId}/orders/${orderId}`, undefined, { query: { companyId: companyId() } }),
  /** The order's project, or null when none is linked (the server answers with an empty body). */
  projectOfOrder: (orderId: number) => http.get<CustomerProjectDTO | undefined>(`/api/projects/orders/${orderId}`, { query: { companyId: companyId() } })
    .then((project) => project ?? null),
  statement: (projectId: number) => http.get<ProjectStatementDTO>(`/api/projects/${projectId}/statement`, { query: { companyId: companyId() } }),
};
