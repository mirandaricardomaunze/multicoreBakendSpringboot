/** Espelha desktop/client/ActivityApiClient.java (perfil de actividade da empresa). */
import { http } from '@/api/http';
import type { ActivityCatalogDTO, CompanyActivityDTO, UpdateCompanyActivityRequest } from '@/contracts/generated';

export const activityApi = {
  catalog: () => http.get<ActivityCatalogDTO>('/api/activity/catalog'),
  company: (companyId: number) => http.get<CompanyActivityDTO>('/api/activity/company', { query: { companyId } }),
  update: (companyId: number, profiles: string[]) =>
    http.put<CompanyActivityDTO>('/api/activity/company', { companyId, profiles } satisfies UpdateCompanyActivityRequest),
};
