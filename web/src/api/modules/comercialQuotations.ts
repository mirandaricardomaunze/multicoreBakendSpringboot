/** Espelha desktop/client/CommercialQuotationApiClient.java */
import { http } from '@/api/http';
import type {
  CancelReasonRequest, CreateQuotationRequest, ExtendQuotationValidityRequest, InvoiceDTO, OrderDTO, QuotationDTO, UpdateQuotationRequest,
} from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

export const comercialQuotationsApi = {
  getQuotationsByCompany: () => http.get<QuotationDTO[]>('/api/comercial/quotations', { query: { companyId: activeCompanyId() } }),
  getOpenQuotationsByCompany: () => http.get<QuotationDTO[]>('/api/comercial/quotations/open', { query: { companyId: activeCompanyId() } }),
  getQuotationById: (id: number) => http.get<QuotationDTO>(`/api/comercial/quotations/${id}`),
  createQuotation: (req: CreateQuotationRequest) => http.post<QuotationDTO>('/api/comercial/quotations', req),
  updateQuotation: (id: number, req: UpdateQuotationRequest) => http.put<QuotationDTO>(`/api/comercial/quotations/${id}`, req),
  sendQuotation: (id: number) => http.post<QuotationDTO>(`/api/comercial/quotations/${id}/send`),
  acceptQuotation: (id: number) => http.post<QuotationDTO>(`/api/comercial/quotations/${id}/accept`),
  rejectQuotation: (id: number, reason: string) =>
    http.post<QuotationDTO>(`/api/comercial/quotations/${id}/reject`, { reason } satisfies CancelReasonRequest),
  cancelQuotation: (id: number) => http.post<QuotationDTO>(`/api/comercial/quotations/${id}/cancel`),
  extendQuotationValidity: (id: number, validUntil: string) =>
    http.post<QuotationDTO>(`/api/comercial/quotations/${id}/extend`, { validUntil } satisfies ExtendQuotationValidityRequest),
  convertQuotation: (id: number) => http.post<OrderDTO>(`/api/comercial/quotations/${id}/convert`),
  convertQuotationToInvoice: (id: number) => http.post<InvoiceDTO>(`/api/comercial/quotations/${id}/convert-to-invoice`),
  renderQuotation: (id: number) => http.getBlob(`/api/print/quotation/${id}`),
  renderQuotationThermal: (id: number) => http.getBlob(`/api/print/quotation/${id}/thermal`),
};
