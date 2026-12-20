/** Espelha desktop/client/HRTimeSheetApiClient.java (ponto, faltas, férias). */
import { http } from '@/api/http';
import type {
  AbsenceDTO, CreateAbsenceRequest, CreateTimeEntryRequest, CreateVacationRequest, TimeEntryDTO, TimeSheetDTO, VacationDTO,
} from '@/contracts/generated';

export const hrTimeSheetApi = {
  getMonthlySheet: (year: number, month: number) => http.get<TimeSheetDTO>(`/api/hr/timesheet/${year}/${month}`),
  getTimeEntries: (year: number, month: number) => http.get<TimeEntryDTO[]>(`/api/hr/timesheet/${year}/${month}/entries`),
  recordTimeEntry: (req: CreateTimeEntryRequest) => http.post<TimeEntryDTO>('/api/hr/timesheet/entries', req),
  deleteTimeEntry: (id: number) => http.delete(`/api/hr/timesheet/entries/${id}`),
  closeTimeSheet: (year: number, month: number) => http.post<TimeSheetDTO>(`/api/hr/timesheet/${year}/${month}/close`),
  reopenTimeSheet: (year: number, month: number, reason: string) =>
    http.post<TimeSheetDTO>(`/api/hr/timesheet/${year}/${month}/reopen`, undefined, { query: { reason } }),

  getAllAbsences: () => http.get<AbsenceDTO[]>('/api/hr/absences'),
  recordAbsence: (req: CreateAbsenceRequest) => http.post<AbsenceDTO>('/api/hr/absences', req),
  deleteAbsence: (id: number) => http.delete(`/api/hr/absences/${id}`),
  justifyAbsence: (id: number, absenceType: string, reason: string, hasDocument: boolean) =>
    http.post<AbsenceDTO>(`/api/hr/absences/${id}/justify`, undefined, { query: { absenceType, reason, hasDocument } }),

  getAllVacations: () => http.get<VacationDTO[]>('/api/hr/vacations'),
  submitVacation: (req: CreateVacationRequest) => http.post<VacationDTO>('/api/hr/vacations', req),
  decideVacation: (id: number, approve: boolean, rejectionReason: string | null) =>
    http.post<VacationDTO>(`/api/hr/vacations/${id}/decide`, { approve, rejectionReason }),
};
