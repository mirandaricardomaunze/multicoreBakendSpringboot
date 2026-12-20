/** Espelha desktop/client/CRMApiClient.java */
import { http } from '@/api/http';
import type {
  ChangeTicketStatusRequest, CreateWorkSheetRequest, CrmCreateTicketRequest, CrmSettingsDTO, CrmSupportTicketDTO,
  UpdateCrmSettingsRequest, UpdateTicketRequest, UpdateWorkSheetRequest, VoidWorkSheetRequest, WorkSheetDTO,
} from '@/contracts/generated';

export const crmApi = {
  getSettings: () => http.get<CrmSettingsDTO>('/api/crm/settings'),
  updateSettings: (req: UpdateCrmSettingsRequest) => http.put<CrmSettingsDTO>('/api/crm/settings', req),
  getAllTickets: () => http.get<CrmSupportTicketDTO[]>('/api/crm/tickets'),
  createTicket: (req: CrmCreateTicketRequest) => http.post<CrmSupportTicketDTO>('/api/crm/tickets', req),
  updateTicket: (id: number, req: UpdateTicketRequest) => http.put<CrmSupportTicketDTO>(`/api/crm/tickets/${id}`, req),
  changeTicketStatus: (id: number, req: ChangeTicketStatusRequest) =>
    http.post<CrmSupportTicketDTO>(`/api/crm/tickets/${id}/status`, req),
  getAllWorkSheets: () => http.get<WorkSheetDTO[]>('/api/crm/worksheets'),
  createWorkSheet: (req: CreateWorkSheetRequest) => http.post<WorkSheetDTO>('/api/crm/worksheets', req),
  updateWorkSheet: (id: number, req: UpdateWorkSheetRequest) => http.put<WorkSheetDTO>(`/api/crm/worksheets/${id}`, req),
  voidWorkSheet: (id: number, req: VoidWorkSheetRequest) => http.post<WorkSheetDTO>(`/api/crm/worksheets/${id}/void`, req),
  billWorkSheet: (id: number) => http.post(`/api/crm/worksheets/${id}/bill`),
  /** Folha de obra em PDF — o papel que o cliente assina. */
  workSheetPdf: (id: number) => http.getBlob(`/api/print/work-sheet/${id}`),
};
