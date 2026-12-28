/** Mirrors desktop/client/ForensicAuditApiClient.java and desktop/client/AuditApiClient.java. */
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

const pageQuery = (page: number, size: number, search?: string) => ({ page, size, q: search?.trim() || undefined });

export const auditApi = {
  /** The company comes from the X-Company-Id header. */
  getLogsByCompany: () => http.get<AuditLogDTO[]>('/api/audit/logs'),
  getLogsMentioning: (reference: string) => http.get<AuditLogDTO[]>('/api/audit/logs/reference', { query: { ref: reference ?? '' } }),
  getLogPage: (page: number, size: number, search?: string) =>
    http.get<PageResponse<AuditLogDTO>>('/api/audit/logs/page', { query: pageQuery(page, size, search) }),
  /** Requests refused for lack of permission; the server answers 403 to anyone but the administrator. */
  getPermissionDenialPage: (page: number, size: number, search?: string) =>
    http.get<PageResponse<AuditLogDTO>>('/api/audit/permission-denials', { query: pageQuery(page, size, search) }),
};
