/** Espelha desktop/client/RecurringContractApiClient.java */
import { http } from '@/api/http';
import type {
  BatchBillingResultDTO, ContractStatus, CreateRecurringContractRequest, RecurringAutoBillingDTO, RecurringContractDTO,
  UpdateRecurringAutoBillingRequest,
} from '@/contracts/generated';

export const recurringApi = {
  listContracts: () => http.get<RecurringContractDTO[]>('/api/recurring/contracts'),
  getContract: (id: number) => http.get<RecurringContractDTO>(`/api/recurring/contracts/${id}`),
  createContract: (req: CreateRecurringContractRequest) => http.post<RecurringContractDTO>('/api/recurring/contracts', req),
  updateStatus: (id: number, status: ContractStatus, billMissedPeriods = false) =>
    http.patch<RecurringContractDTO>(`/api/recurring/contracts/${id}/status?status=${status}&billMissedPeriods=${billMissedPeriods}`),
  /** Due dates a suspended contract has not billed (shown before reactivating). */
  missedPeriods: (id: number) => http.get<string[]>(`/api/recurring/contracts/${id}/missed-periods`),
  runBatchBilling: (referenceDate?: string) =>
    http.post<BatchBillingResultDTO>('/api/recurring/contracts/batch-billing', undefined, { query: { referenceDate } }),
  getAutoBilling: () => http.get<RecurringAutoBillingDTO>('/api/recurring/contracts/auto-billing'),
  setAutoBilling: (enabled: boolean) =>
    http.put<RecurringAutoBillingDTO>('/api/recurring/contracts/auto-billing', { enabled } satisfies UpdateRecurringAutoBillingRequest),
};
