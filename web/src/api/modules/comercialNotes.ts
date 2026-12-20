/** Espelha desktop/client/CreditNoteApiClient.java e DebitNoteApiClient.java */
import { http } from '@/api/http';
import type { CreateCreditNoteRequest, CreateDebitNoteRequest, CreditNoteDTO, DebitNoteDTO, ReturnedQtyDTO } from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

/** Record RejectRequest(String rejectionReason) interno aos clientes do desktop. */
interface RejectRequest { rejectionReason: string }

export const comercialCreditNotesApi = {
  findByCompany: () => http.get<CreditNoteDTO[]>('/api/credit-notes', { query: { companyId: activeCompanyId() } }),
  create: (req: CreateCreditNoteRequest) => http.post<CreditNoteDTO>('/api/credit-notes', req),
  approve: (id: number) => http.post<CreditNoteDTO>(`/api/credit-notes/${id}/approve`),
  reject: (id: number, reason: string) =>
    http.post<CreditNoteDTO>(`/api/credit-notes/${id}/reject`, { rejectionReason: reason } satisfies RejectRequest),
  getReturnedQuantities: (invoiceId: number) =>
    http.get<ReturnedQtyDTO[]>('/api/credit-notes/returned-quantities', { query: { invoiceId } }),
  render: (id: number) => http.getBlob(`/api/print/credit-note/${id}`),
};

export const comercialDebitNotesApi = {
  findByCompany: () => http.get<DebitNoteDTO[]>('/api/debit-notes', { query: { companyId: activeCompanyId() } }),
  create: (req: CreateDebitNoteRequest) => http.post<DebitNoteDTO>('/api/debit-notes', req),
  approve: (id: number) => http.post<DebitNoteDTO>(`/api/debit-notes/${id}/approve`),
  reject: (id: number, reason: string) =>
    http.post<DebitNoteDTO>(`/api/debit-notes/${id}/reject`, { rejectionReason: reason } satisfies RejectRequest),
  render: (id: number) => http.getBlob(`/api/print/debit-note/${id}`),
};
