/** Espelha desktop/client/CashFlowForecastApiClient.java */
import { http } from '@/api/http';
import type { CashFlowForecastDTO } from '@/contracts/generated';

export const cashFlowForecastApi = {
  getForecast: () => http.get<CashFlowForecastDTO>('/api/finance/forecast'),
  getForecastPdf: () => http.getBlob('/api/finance/forecast/pdf'),
};
