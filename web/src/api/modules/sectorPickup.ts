/** Espelha desktop/client/PickupApiClient.java (Levantamentos — material pago por levantar). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type {
  EligibleInvoiceDTO, IssuePickupRequest, MaterialPickupDTO, OpenPickupAccountRequest, PendingPickupStockDTO,
  PickupAccountDTO, PickupAccountSummaryDTO, PickupContingencyIncidentDTO, ResolvePickupIncidentRequest, CancelPickupRequest,
} from '@/contracts/generated';

export const sectorPickupApi = {
  accounts: () => http.get<PickupAccountSummaryDTO[]>('/api/pickups/accounts', { query: { companyId: companyId() } }),
  account: (accountId: number) => http.get<PickupAccountDTO>(`/api/pickups/accounts/${accountId}`, { query: { companyId: companyId() } }),
  open: (req: OpenPickupAccountRequest) => http.post<PickupAccountDTO>('/api/pickups/accounts', req),
  eligibleInvoices: (search?: string | null) =>
    http.get<EligibleInvoiceDTO[]>('/api/pickups/eligible-invoices', { query: { companyId: companyId(), search: search?.trim() || undefined } }),
  pendingStock: () => http.get<PendingPickupStockDTO[]>('/api/pickups/pending-stock', { query: { companyId: companyId() } }),
  issue: (req: IssuePickupRequest) => http.post<MaterialPickupDTO>('/api/pickups/slips', req),
  reviewNeededIncidents: () =>
    http.get<PickupContingencyIncidentDTO[]>('/api/pickups/incidents/review-needed', { query: { companyId: companyId() } }),
  resolveIncident: (incidentId: number, req: ResolvePickupIncidentRequest) =>
    http.post<PickupContingencyIncidentDTO>(`/api/pickups/incidents/${incidentId}/resolve`, req),
  cancel: (pickupId: number, reason: string) =>
    http.post<MaterialPickupDTO>(`/api/pickups/slips/${pickupId}/cancel`, { companyId: companyId(), reason } satisfies CancelPickupRequest),
  slipPdf: (pickupId: number) => http.getBlob(`/api/pickups/slips/${pickupId}/pdf`, 'application/pdf', { query: { companyId: companyId() } }),
};
