/** Espelha desktop/client/VariantsApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { AddVariantValuesRequest, CreateVariantFamilyRequest, SetFamilyPriceRequest, VariantFamilyDTO } from '@/contracts/generated';

export const sectorVariantsApi = {
  families: () => http.get<VariantFamilyDTO[]>('/api/variants/families', { query: { companyId: companyId() } }),
  create: (req: CreateVariantFamilyRequest) => http.post<VariantFamilyDTO>('/api/variants/families', req),
  addValues: (familyId: number, req: AddVariantValuesRequest) => http.post<VariantFamilyDTO>(`/api/variants/families/${familyId}/values`, req),
  setPrice: (familyId: number, unitPrice: number) =>
    http.put<VariantFamilyDTO>(`/api/variants/families/${familyId}/price`, { companyId: companyId(), unitPrice } satisfies SetFamilyPriceRequest),
};
