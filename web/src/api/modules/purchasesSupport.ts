/**
 * Chamadas auxiliares usadas pelo ecrã de Compras do desktop:
 *  - AccountStatementApiClient (extracto de fornecedor),
 *  - FinanceApiClient.getAllAccounts (contas de tesouraria para pagar/receber),
 *  - ExchangeRateApiClient.propose / baseCurrency (câmbio proposto em documentos e pagamentos).
 */
import { http } from '@/api/http';
import type { BaseCurrencyDTO, ProposedExchangeRateDTO, SupplierStatementDTO, TreasuryAccountDTO } from '@/contracts/generated';

export const purchasesSupportApi = {
  getSupplierStatement: (supplierId: number, startDate?: string, endDate?: string) =>
    http.get<SupplierStatementDTO>('/api/purchases/statements/supplier', { query: { supplierId, startDate, endDate } }),
  getSupplierStatementPdf: (supplierId: number, startDate?: string, endDate?: string) =>
    http.getBlob('/api/purchases/statements/supplier/pdf', 'application/pdf', { query: { supplierId, startDate, endDate } }),
  getAllAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),
  proposeExchangeRate: (currency: string, date: string) =>
    http.get<ProposedExchangeRateDTO>('/api/exchange-rates/proposal', { query: { currency, date } }),
  baseCurrency: () => http.get<BaseCurrencyDTO>('/api/exchange-rates/base-currency'),
};
