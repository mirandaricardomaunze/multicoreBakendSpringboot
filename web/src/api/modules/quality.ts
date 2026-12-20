/** Espelha desktop/client/QualityApiClient.java (EPIs, equipamentos e atribuições a colaboradores). */
import { http } from '@/api/http';
import type {
  AssignmentStatus, EquipmentAssignmentRequest, EquipmentCreateRequest, EquipmentDTO, ExpiredWorkerAlertDTO, PageResponse,
  QualityKpiDTO, WorkerEquipmentAssignmentDTO,
} from '@/contracts/generated';

export const qualityApi = {
  searchEquipments: (companyId: number, search: string | null, page: number, size: number) =>
    http.get<PageResponse<EquipmentDTO>>('/api/quality/equipments', { query: { companyId, page, size, search: search?.trim() || undefined } }),
  listActiveEquipments: (companyId: number) => http.get<EquipmentDTO[]>('/api/quality/equipments/active', { query: { companyId } }),
  createEquipment: (req: EquipmentCreateRequest) => http.post<EquipmentDTO>('/api/quality/equipments', req),
  updateEquipment: (id: number, req: EquipmentCreateRequest) => http.put<EquipmentDTO>(`/api/quality/equipments/${id}`, req),
  searchAssignments: (companyId: number, status: AssignmentStatus | null, employeeId: number | null, search: string | null, page: number, size: number) =>
    http.get<PageResponse<WorkerEquipmentAssignmentDTO>>('/api/quality/assignments', {
      query: { companyId, page, size, status: status ?? undefined, employeeId: employeeId ?? undefined, search: search?.trim() || undefined },
    }),
  assignEquipment: (req: EquipmentAssignmentRequest) => http.post<WorkerEquipmentAssignmentDTO>('/api/quality/assignments', req),
  renewAssignment: (id: number, companyId: number, newAssignedDate: string | null, notes: string | null) =>
    http.post<WorkerEquipmentAssignmentDTO>(`/api/quality/assignments/${id}/renew`, undefined, {
      query: { companyId, newAssignedDate: newAssignedDate ?? undefined, notes: notes?.trim() || undefined },
    }),
  returnAssignment: (id: number, companyId: number, notes: string | null) =>
    http.post(`/api/quality/assignments/${id}/return`, undefined, { query: { companyId, notes: notes?.trim() || undefined } }),
  getExpiredWorkerAlerts: (companyId: number) => http.get<ExpiredWorkerAlertDTO[]>('/api/quality/expired-workers', { query: { companyId } }),
  getQualityKpis: (companyId: number) => http.get<QualityKpiDTO>('/api/quality/kpis', { query: { companyId } }),
  getDeliverySheetPdf: (assignmentId: number, companyId?: number | null) =>
    http.getBlob(`/api/quality/assignments/${assignmentId}/delivery-sheet`, 'application/pdf', { query: { companyId: companyId ?? undefined } }),
};
