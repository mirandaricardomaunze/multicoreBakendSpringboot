/** Espelha desktop/client/CommercialInvoiceApiClient.java (faturas, recibos, prestações e devoluções). */
import { http } from '@/api/http';
import type {
  CancelReasonRequest, CreateInstallmentPlanRequest, CreateInvoiceRequest, CreateReceiptRequest, InvoiceDTO, InvoiceInstallmentDTO,
  PageResponse, ReceiptDTO, ReturnableInvoiceLineDTO, SalesReturnWizardRequest, SalesReturnWizardResultDTO,
} from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

export const comercialInvoicesApi = {
  getInvoicePage: (page: number, size: number) =>
    http.get<PageResponse<InvoiceDTO>>('/api/comercial/invoices/page', { query: { companyId: activeCompanyId(), page, size } }),
  getInvoicesByCompany: () => http.get<InvoiceDTO[]>('/api/comercial/invoices', { query: { companyId: activeCompanyId() } }),
  searchInvoices: (query: string) => http.get<InvoiceDTO[]>(`/api/comercial/invoices/search?query=${encodeURIComponent(query)}`),
  getOutstandingInvoicesByCompany: () =>
    http.get<InvoiceDTO[]>('/api/comercial/invoices/outstanding', { query: { companyId: activeCompanyId() } }),
  createInvoice: (req: CreateInvoiceRequest) => http.post<InvoiceDTO>('/api/comercial/invoices', req),
  cancelInvoice: (id: number, reason: string) => http.post(`/api/comercial/invoices/${id}/cancel`, { reason } satisfies CancelReasonRequest),

  getReceiptsByCompany: () => http.get<ReceiptDTO[]>('/api/comercial/receipts', { query: { companyId: activeCompanyId() } }),
  createReceipt: (req: CreateReceiptRequest) => http.post<ReceiptDTO>('/api/comercial/receipts', req),
  cancelReceipt: (id: number, reason: string) => http.post(`/api/comercial/receipts/${id}/cancel`, { reason } satisfies CancelReasonRequest),

  renderInvoice: (id: number) => http.getBlob(`/api/print/invoice/${id}`),
  renderInvoiceThermal: (id: number) => http.getBlob(`/api/print/invoice/${id}/thermal`),
  renderGuide: (invoiceId: number) => http.getBlob(`/api/print/guide/${invoiceId}`),

  createInvoiceInstallmentPlan: (id: number, req: CreateInstallmentPlanRequest) =>
    http.post<InvoiceInstallmentDTO[]>(`/api/comercial/invoices/${id}/installments`, req),
  getInvoiceInstallments: (id: number) => http.get<InvoiceInstallmentDTO[]>(`/api/comercial/invoices/${id}/installments`),
  /** O valor entra por recibo (RC) na conta indicada; o plano acompanha. */
  payInvoiceInstallment: (id: number, amount: number, financeAccountId: number) =>
    http.post<InvoiceInstallmentDTO[]>(`/api/comercial/invoices/${id}/installments/pay`, undefined, { query: { amount, financeAccountId } }),

  getReturnableInvoiceLines: (id: number) => http.get<ReturnableInvoiceLineDTO[]>(`/api/comercial/invoices/${id}/returnable-lines`),
  processSalesReturn: (id: number, req: SalesReturnWizardRequest) =>
    http.post<SalesReturnWizardResultDTO>(`/api/comercial/invoices/${id}/sales-return`, req),
};
