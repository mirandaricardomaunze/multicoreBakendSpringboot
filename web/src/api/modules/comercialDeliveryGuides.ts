/**
 * Espelha desktop/client/CommercialDeliveryGuideApiClient.java, DeliveryScheduleApiClient.java (agenda, entrega, devoluções na obra)
 * e FleetApiClient.listVehicles (só leitura, para escolher a viatura).
 */
import { http } from '@/api/http';
import type {
  ConfirmDeliveryRequest, CreateDeliveryGuideRequest, CreateStandaloneDeliveryGuideRequest, DeliveryAgendaDTO, DeliveryGuideDTO, DeliveryProofDTO,
  DeliveryScheduleDTO, InvoiceDTO, MarkNotDeliveredRequest, RegisterSiteReturnRequest, ScheduleDeliveryRequest, SiteReturnDTO, VehicleDTO,
} from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

/** Record RejectGuideRequest(String rejectionReason) do desktop. */
interface RejectGuideRequest { rejectionReason: string }

export const comercialDeliveryGuidesApi = {
  getDeliveryGuidesByCompany: () =>
    http.get<DeliveryGuideDTO[]>('/api/comercial/delivery-guides', { query: { companyId: activeCompanyId() } }),
  getDeliveryGuideById: (id: number) => http.get<DeliveryGuideDTO>(`/api/comercial/delivery-guides/${id}`),
  createDeliveryGuide: (req: CreateDeliveryGuideRequest) => http.post<DeliveryGuideDTO>('/api/comercial/delivery-guides', req),
  createStandaloneDeliveryGuide: (req: CreateStandaloneDeliveryGuideRequest) =>
    http.post<DeliveryGuideDTO>('/api/comercial/delivery-guides/standalone', req),
  approveDeliveryGuide: (id: number) => http.post<DeliveryGuideDTO>(`/api/comercial/delivery-guides/${id}/approve`),
  billDeliveryGuide: (id: number) => http.post<InvoiceDTO>(`/api/comercial/delivery-guides/${id}/bill`),
  rejectDeliveryGuide: (id: number, reason: string) =>
    http.post<DeliveryGuideDTO>(`/api/comercial/delivery-guides/${id}/reject`, { rejectionReason: reason } satisfies RejectGuideRequest),
  cancelDeliveryGuide: (id: number) => http.post<DeliveryGuideDTO>(`/api/comercial/delivery-guides/${id}/cancel`),
  renderDeliveryGuide: (id: number) => http.getBlob(`/api/print/delivery-guide/${id}`),

  // DeliveryScheduleApiClient
  agenda: (day: string, vehicleId: number | null) =>
    http.get<DeliveryAgendaDTO>('/api/comercial/delivery-guides/agenda', { query: { day, vehicleId: vehicleId ?? undefined } }),
  scheduleDelivery: (guideId: number, req: ScheduleDeliveryRequest) =>
    http.post<DeliveryScheduleDTO>(`/api/comercial/delivery-guides/${guideId}/schedule`, req),
  markNotDelivered: (guideId: number, reason: string) =>
    http.post<DeliveryScheduleDTO>(`/api/comercial/delivery-guides/${guideId}/not-delivered`, { reason } satisfies MarkNotDeliveredRequest),
  confirmDelivery: (guideId: number, req: ConfirmDeliveryRequest) =>
    http.post<DeliveryProofDTO>(`/api/comercial/delivery-guides/${guideId}/deliver`, req),
  siteReturns: (guideId: number) => http.get<SiteReturnDTO[]>(`/api/comercial/delivery-guides/${guideId}/site-returns`),
  registerSiteReturn: (guideId: number, req: RegisterSiteReturnRequest) =>
    http.post<SiteReturnDTO>(`/api/comercial/delivery-guides/${guideId}/site-returns`, req),
  receiveSiteReturn: (returnId: number) => http.post<SiteReturnDTO>(`/api/comercial/delivery-guides/site-returns/${returnId}/receive`),

  // FleetApiClient.listVehicles (leitura)
  listVehicles: () => http.get<VehicleDTO[]>('/api/fleet/vehicles'),
};
