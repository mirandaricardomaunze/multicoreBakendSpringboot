/** Espelha desktop/client/HRContractApiClient.java */
import { http } from '@/api/http';
import type { ContractAlertsDTO, CreateContractRequest, EmploymentContractDTO, RenewContractRequest } from '@/contracts/generated';

export const hrContractsApi = {
  getAllContracts: () => http.get<EmploymentContractDTO[]>('/api/hr/contracts'),
  createContract: (req: CreateContractRequest) => http.post<EmploymentContractDTO>('/api/hr/contracts', req),
  activateContract: (id: number) => http.post<EmploymentContractDTO>(`/api/hr/contracts/${id}/activate`),
  renewContract: (id: number, req: RenewContractRequest) => http.post<EmploymentContractDTO>(`/api/hr/contracts/${id}/renew`, req),
  terminateContract: (id: number, terminationDate: string | null, reason: string) =>
    http.post<EmploymentContractDTO>(`/api/hr/contracts/${id}/terminate`, undefined, { query: { reason, terminationDate } }),
  renderContract: (id: number) => http.getBlob(`/api/print/employment-contract/${id}`),
  getContractAlerts: () => http.get<ContractAlertsDTO>('/api/hr/contracts/alerts'),
};
