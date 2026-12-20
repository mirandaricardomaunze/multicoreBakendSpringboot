/** Espelha desktop/client/HREmployeeApiClient.java (colaboradores, saúde ocupacional, documentos). */
import { http } from '@/api/http';
import type {
  EmployeeDTO, UpsertEmployeeRequest, OccupationalHealthSummaryDTO, OccupationalHealthExamDTO,
  SaveOccupationalHealthExamRequest, HealthProviderDTO, MissingHealthExamDTO, OccupationalHealthCostDTO,
  OccupationalHealthAttachmentDTO, EmployeeDocumentDTO, SaveEmployeeDocumentRequest,
} from '@/contracts/generated';

export const hrEmployeesApi = {
  getAllEmployees: () => http.get<EmployeeDTO[]>('/api/hr/employees'),
  createEmployee: (req: UpsertEmployeeRequest) => http.post<EmployeeDTO>('/api/hr/employees', req),
  updateEmployee: (id: number, req: UpsertEmployeeRequest) => http.put<EmployeeDTO>(`/api/hr/employees/${id}`, req),
  changeEmployeeStatus: (id: number, status: string) => http.post<EmployeeDTO>(`/api/hr/employees/${id}/status`, { status }),

  getOccupationalHealthSummary: (employeeId: number) =>
    http.get<OccupationalHealthSummaryDTO>(`/api/hr/occupational-health/employee/${employeeId}/summary`),
  getOccupationalHealthHistory: (employeeId: number) =>
    http.get<OccupationalHealthExamDTO[]>(`/api/hr/occupational-health/employee/${employeeId}`),
  getExpiringOccupationalHealthExams: () => http.get<OccupationalHealthExamDTO[]>('/api/hr/occupational-health/expiring'),
  registerOccupationalHealthExam: (req: SaveOccupationalHealthExamRequest) =>
    http.post<OccupationalHealthExamDTO>('/api/hr/occupational-health', req),
  getHealthProviders: () => http.get<HealthProviderDTO[]>('/api/hr/occupational-health/providers'),
  getEmployeesMissingHealthExam: () => http.get<MissingHealthExamDTO[]>('/api/hr/occupational-health/missing'),
  getOccupationalHealthCosts: (from: string, to: string) =>
    http.get<OccupationalHealthCostDTO>('/api/hr/occupational-health/costs', { query: { from, to } }),
  getOccupationalHealthAttachment: (examId: number) =>
    http.get<OccupationalHealthAttachmentDTO>(`/api/hr/occupational-health/exam/${examId}/attachment`),
  payOccupationalHealthExam: (examId: number) =>
    http.post<OccupationalHealthExamDTO>(`/api/hr/occupational-health/${examId}/pay`),

  getEmployeeDocuments: (employeeId: number) =>
    http.get<EmployeeDocumentDTO[]>(`/api/hr/employee-documents/employee/${employeeId}`),
  getExpiringEmployeeDocuments: () => http.get<EmployeeDocumentDTO[]>('/api/hr/employee-documents/expiring'),
  saveEmployeeDocument: (req: SaveEmployeeDocumentRequest) => http.post<EmployeeDocumentDTO>('/api/hr/employee-documents', req),
  deleteEmployeeDocument: (id: number) => http.delete(`/api/hr/employee-documents/${id}`),
};
