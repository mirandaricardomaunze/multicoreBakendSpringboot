/** Espelha desktop/client/AdvancesApiClient.java (Adiantamentos / sinais de clientes). */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { ApplyAdvanceRequest, CustomerAdvanceDTO, ReceiveAdvanceRequest, RefundAdvanceRequest } from '@/contracts/generated';

export const sectorAdvancesApi = {
  list: () => http.get<CustomerAdvanceDTO[]>('/api/advances', { query: { companyId: companyId() } }),
  receive: (req: ReceiveAdvanceRequest) => http.post<CustomerAdvanceDTO>('/api/advances', req),
  receiptPdf: (receiptId: number) => http.getBlob(`/api/print/receipt/document/${receiptId}`),
  refund: (advanceId: number, reason: string) =>
    http.post<CustomerAdvanceDTO>(`/api/advances/${advanceId}/refund`, { companyId: companyId(), reason } satisfies RefundAdvanceRequest),
  apply: (advanceId: number, invoiceId: number) =>
    http.post<CustomerAdvanceDTO>(`/api/advances/${advanceId}/apply`, { companyId: companyId(), invoiceId } satisfies ApplyAdvanceRequest),
};
