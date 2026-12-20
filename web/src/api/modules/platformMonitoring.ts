/** Espelha desktop/client/SystemMonitoringApiClient.java — usado pelo separador "Saúde & Diagnóstico" da Plataforma. */
import { http } from '@/api/http';
import type {
  SystemAlertIncidentDTO, SystemAlertTestResultDTO, SystemDiagnosticsExportDTO, SystemHealthDTO, TenantHealthDTO,
} from '@/contracts/generated';

export const platformMonitoringApi = {
  getSystemHealth: () => http.get<SystemHealthDTO>('/api/monitoring/system-health'),
  getDiagnosticsExport: () => http.get<SystemDiagnosticsExportDTO>('/api/monitoring/diagnostics-export'),
  getTenantsHealth: () => http.get<TenantHealthDTO[]>('/api/monitoring/tenants-health'),
  getIncidents: () => http.get<SystemAlertIncidentDTO[]>('/api/monitoring/incidents'),
  testEmailAlert: (recipientEmail?: string) =>
    http.post<SystemAlertTestResultDTO>('/api/monitoring/test-email-alert', undefined, {
      query: { recipientEmail: recipientEmail?.trim() || undefined },
    }),
};
