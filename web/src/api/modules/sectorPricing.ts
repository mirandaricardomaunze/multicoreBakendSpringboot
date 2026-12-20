/** Espelha desktop/client/PricingApiClient.java e desktop/client/PromotionApiClient.java (módulo Preços). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  AssignClientPriceListRequest, ClientPriceListDTO, CreatePromotionRequest, PriceListDTO, PriceListItemDTO, PromotionDTO,
  ResolvedPriceDTO, SavePriceListItemRequest, SavePriceListRequest,
} from '@/contracts/generated';

export const sectorPricingApi = {
  lists: () => http.get<PriceListDTO[]>('/api/pricing/lists', { query: { companyId: companyId() } }),
  save: (req: SavePriceListRequest) => http.put<PriceListDTO>('/api/pricing/lists', req),
  delete: (priceListId: number) => http.delete(`/api/pricing/lists/${priceListId}`, { query: { companyId: companyId() } }),
  items: (priceListId: number) =>
    http.get<PriceListItemDTO[]>(`/api/pricing/lists/${priceListId}/items`, { query: { companyId: companyId() } }),
  saveItem: (req: SavePriceListItemRequest) => http.put<PriceListItemDTO>('/api/pricing/items', req),
  deleteItem: (itemId: number) => http.delete(`/api/pricing/items/${itemId}`, { query: { companyId: companyId() } }),
  clients: (priceListId: number) =>
    http.get<ClientPriceListDTO[]>(`/api/pricing/lists/${priceListId}/clients`, { query: { companyId: companyId() } }),
  clientAssignment: (clientId: number) =>
    http.get<ClientPriceListDTO>(`/api/pricing/clients/${clientId}`, { query: { companyId: companyId() } }),
  /** priceListId null → o cliente volta ao preço normal. */
  assign: (clientId: number, priceListId: number | null) => {
    const body: AssignClientPriceListRequest = { companyId: companyId(), clientId, priceListId };
    return http.put<ClientPriceListDTO>('/api/pricing/clients', body);
  },
  resolve: (clientId: number | null, productId: number, quantity: number) =>
    http.get<ResolvedPriceDTO>('/api/pricing/resolve', { query: { companyId: companyId(), clientId, productId, quantity } }),
};

export const sectorPromotionApi = {
  findByCompany: () => http.get<PromotionDTO[]>('/api/promotions', { query: { companyId: companyId() } }),
  createPromotion: (req: CreatePromotionRequest) => http.post<PromotionDTO>('/api/promotions', req),
  setActive: (id: number, active: boolean) => http.post<PromotionDTO>(`/api/promotions/${id}/active`, undefined, { query: { active } }),
};
