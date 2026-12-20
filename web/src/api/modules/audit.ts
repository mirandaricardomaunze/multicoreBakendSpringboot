/** Espelha desktop/client/ForensicAuditApiClient.java e desktop/client/AuditApiClient.java */
import { http } from '@/api/http';
import type { AuditLogDTO, ForensicAuditSummaryDTO, ForensicCategory, ForensicSeverity, PageResponse } from '@/contracts/generated';

export interface ForensicFilters {
  startDate?: string | null;
  endDate?: string | null;
  severity?: ForensicSeverity | null;
  category?: ForensicCategory | null;
  operator?: string | null;
}

const forensicQuery = (f: ForensicFilters) => ({
  startDate: f.startDate || undefined,
  endDate: f.endDate || undefined,
  severity: f.severity || undefined,
  category: f.category || undefined,
  operator: f.operator?.trim() || undefined,
});

export const forensicAuditApi = {
  getSummary: (f: ForensicFilters) => http.get<ForensicAuditSummaryDTO>('/api/audit/forensic', { query: forensicQuery(f) }),
  getPdf: (f: ForensicFilters) => http.getBlob('/api/audit/forensic/pdf', 'application/pdf', { query: forensicQuery(f) }),
};

export const auditApi = {
  /** A empresa vem do X-Company-Id. */
  getLogsByCompany: () => http.get<AuditLogDTO[]>('/api/audit/logs'),
  getLogsMentioning: (reference: string) => http.get<AuditLogDTO[]>('/api/audit/logs/reference', { query: { ref: reference ?? '' } }),
  getLogPage: (page: number, size: number, search?: string) =>
    http.get<PageResponse<AuditLogDTO>>('/api/audit/logs/page', { query: { page, size, q: search?.trim() || undefined } }),
};
