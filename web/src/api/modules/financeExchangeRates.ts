/** Espelha desktop/client/ExchangeRateApiClient.java */
import { http } from '@/api/http';
import type {
  BaseCurrencyDTO, ChangeBaseCurrencyRequest, CorrectExchangeRateRequest, CreateExchangeRateRequest,
  ExchangeRateDTO, ProposedExchangeRateDTO,
} from '@/contracts/generated';

export const exchangeRateApi = {
  list: () => http.get<ExchangeRateDTO[]>('/api/exchange-rates'),
  create: (currency: string, rateDate: string, rate: number) => {
    const body: CreateExchangeRateRequest = { currency, rateDate, rate };
    return http.post<ExchangeRateDTO>('/api/exchange-rates', body);
  },
  correct: (id: number, rate: number) => {
    const body: CorrectExchangeRateRequest = { rate };
    return http.put<ExchangeRateDTO>(`/api/exchange-rates/${id}`, body);
  },
  propose: (currency: string, date: string) =>
    http.get<ProposedExchangeRateDTO>('/api/exchange-rates/proposal', { query: { currency, date } }),
  baseCurrency: () => http.get<BaseCurrencyDTO>('/api/exchange-rates/base-currency'),
  changeBaseCurrency: (currency: string) => {
    const body: ChangeBaseCurrencyRequest = { currency };
    return http.put<BaseCurrencyDTO>('/api/exchange-rates/base-currency', body);
  },
};
