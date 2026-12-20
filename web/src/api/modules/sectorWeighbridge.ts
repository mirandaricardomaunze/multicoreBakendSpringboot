/** Espelha desktop/client/WeighbridgeApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { FirstWeighingRequest, SecondWeighingRequest, WeighingTicketDTO } from '@/contracts/generated';

export const sectorWeighbridgeApi = {
  tickets: (days: number) => http.get<WeighingTicketDTO[]>('/api/weighbridge/tickets', { query: { companyId: companyId(), days } }),
  first: (req: FirstWeighingRequest) => http.post<WeighingTicketDTO>('/api/weighbridge/tickets', req),
  second: (id: number, req: SecondWeighingRequest) => http.post<WeighingTicketDTO>(`/api/weighbridge/tickets/${id}/second`, req),
  pdf: (id: number) => http.getBlob(`/api/weighbridge/tickets/${id}/pdf`, 'application/pdf', { query: { companyId: companyId() } }),
};
