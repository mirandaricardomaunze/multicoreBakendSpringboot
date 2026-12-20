/** Espelha desktop/client/CustomOrdersApiClient.java (Agenda de Encomendas). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  CustomOrderDTO, CustomOrderStage, CustomOrderStageRequest, SaveCustomOrderRequest, SendToPlanResultDTO,
} from '@/contracts/generated';

export const sectorCustomOrdersApi = {
  agenda: (from: string, to: string) =>
    http.get<CustomOrderDTO[]>('/api/custom-orders/agenda', { query: { companyId: companyId(), from, to } }),
  save: (orderId: number, req: SaveCustomOrderRequest) => http.put<CustomOrderDTO>(`/api/custom-orders/${orderId}`, req),
  stage: (orderId: number, stage: CustomOrderStage) =>
    http.post<CustomOrderDTO>(`/api/custom-orders/${orderId}/stage`, { companyId: companyId(), stage } satisfies CustomOrderStageRequest),
  sendToPlan: (orderId: number) =>
    http.post<SendToPlanResultDTO>(`/api/custom-orders/${orderId}/send-to-plan`, undefined, { query: { companyId: companyId() } }),
  image: (orderId: number) => http.getBlob(`/api/custom-orders/${orderId}/image`, '*/*' /* a imagem vem como application/octet-stream */, { query: { companyId: companyId() } }),
  sheet: (orderId: number) => http.getBlob(`/api/custom-orders/${orderId}/sheet`, 'application/pdf', { query: { companyId: companyId() } }),
};
