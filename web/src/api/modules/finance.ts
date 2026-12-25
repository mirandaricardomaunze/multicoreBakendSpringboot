/** Espelha desktop/client/FinanceApiClient.java (+ CommercialInvoiceApiClient.getAllInvoices usado pelo recebimento). */
import { http } from '@/api/http';
import type { CreateTreasuryAccountRequest, InvoiceDTO, PageResponse, PayInvoiceRequest, TreasuryAccountDTO, TreasuryTransactionDTO } from '@/contracts/generated';

export const financeApi = {
  getAllAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),
  /** Opens a cash or bank account in the active company (manager or administrator). */
  openAccount: (body: CreateTreasuryAccountRequest) => http.post<TreasuryAccountDTO>('/api/finance/accounts', body),
  getAllTransactions: () => http.get<TreasuryTransactionDTO[]>('/api/finance/transactions'),
  getTransactionsPage: (page: number, size: number) =>
    http.get<PageResponse<TreasuryTransactionDTO>>('/api/finance/transactions/page', { query: { page, size } }),
  payInvoice: (invoiceId: number, accountId: number) => {
    const body: PayInvoiceRequest = { invoiceId, accountId };
    return http.post('/api/finance/pay-invoice', body);
  },
  /** ComercialApiClient.getAllInvoices → CommercialInvoiceApiClient (facturas cobráveis para o recebimento). */
  getAllInvoices: () => http.get<InvoiceDTO[]>('/api/comercial/invoices'),
};
