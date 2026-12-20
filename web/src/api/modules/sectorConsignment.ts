/** Espelha desktop/client/ConsignmentApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { ConsignmentDTO, DeliverConsignmentRequest, SettleConsignmentRequest } from '@/contracts/generated';

export const sectorConsignmentApi = {
  list: (days: number) => http.get<ConsignmentDTO[]>('/api/consignments', { query: { companyId: companyId(), days } }),
  deliver: (req: DeliverConsignmentRequest) => http.post<ConsignmentDTO>('/api/consignments', req),
  settle: (id: number, req: SettleConsignmentRequest) => http.post<ConsignmentDTO>(`/api/consignments/${id}/settle`, req),
};
