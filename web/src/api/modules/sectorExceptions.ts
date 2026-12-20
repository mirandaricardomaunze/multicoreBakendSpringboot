/** Espelha desktop/client/ExceptionsApiClient.java */
import { http } from '@/api/http';
import { companyId } from '@/api/modules/sectorLookups';
import type { ExceptionReportDTO } from '@/contracts/generated';

export const sectorExceptionsApi = {
  report: (from: string, to: string) => http.get<ExceptionReportDTO>('/api/exceptions', { query: { companyId: companyId(), from, to } }),
  pdf: (from: string, to: string) => http.getBlob('/api/exceptions/pdf', 'application/pdf', { query: { companyId: companyId(), from, to } }),
};
