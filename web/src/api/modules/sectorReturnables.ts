/** Espelha desktop/client/ReturnablesApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  ChargeReturnablesRequest, RecordReturnableRequest, ReturnableBalanceDTO, ReturnableItemDTO, ReturnableMovementDTO, SaveReturnableItemRequest,
} from '@/contracts/generated';

export const sectorReturnablesApi = {
  items: () => http.get<ReturnableItemDTO[]>('/api/returnables/items', { query: { companyId: companyId() } }),
  saveItem: (req: SaveReturnableItemRequest) => http.put<ReturnableItemDTO>('/api/returnables/items', req),
  balances: () => http.get<ReturnableBalanceDTO[]>('/api/returnables/balances', { query: { companyId: companyId() } }),
  movements: (days: number) => http.get<ReturnableMovementDTO[]>('/api/returnables/movements', { query: { companyId: companyId(), days } }),
  record: (req: RecordReturnableRequest) => http.post<ReturnableMovementDTO>('/api/returnables/movements', req),
  charge: (req: ChargeReturnablesRequest) => http.post<ReturnableMovementDTO>('/api/returnables/charges', req),
};
