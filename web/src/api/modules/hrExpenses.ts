/** Espelha desktop/client/HRExpensesAndBenefitsApiClient.java (despesas, salários, acréscimos, políticas, descontos, cessações). */
import { http } from '@/api/http';
import type {
  CreateExpenseClaimRequest, CreatePayrollDeductionRequest, CreateSalaryChangeRequest, CreateTerminationRequest, ExpenseClaimDTO,
  HrPolicyConfigDTO, OvertimeRateConfigDTO, PayrollDeductionDTO, SalaryChangeDTO, SaveHrPolicyConfigRequest,
  SaveOvertimeRateConfigRequest, TerminationDTO,
} from '@/contracts/generated';

export const hrExpensesApi = {
  getAllExpenses: () => http.get<ExpenseClaimDTO[]>('/api/hr/expenses'),
  submitExpense: (req: CreateExpenseClaimRequest) => http.post<ExpenseClaimDTO>('/api/hr/expenses', req),

  getSalaryHistory: (employeeId: number) => http.get<SalaryChangeDTO[]>(`/api/hr/employees/${employeeId}/salary-history`),
  registerSalaryChange: (req: CreateSalaryChangeRequest) => http.post<SalaryChangeDTO>('/api/hr/salary-changes', req),

  getOvertimeRates: () => http.get<OvertimeRateConfigDTO[]>('/api/hr/overtime-rates'),
  saveOvertimeRates: (req: SaveOvertimeRateConfigRequest) => http.post<OvertimeRateConfigDTO>('/api/hr/overtime-rates', req),
  deactivateOvertimeRates: (id: number) => http.delete(`/api/hr/overtime-rates/${id}`),

  getHrPolicies: () => http.get<HrPolicyConfigDTO[]>('/api/hr/payroll/policy'),
  createHrPolicy: (req: SaveHrPolicyConfigRequest) => http.post<HrPolicyConfigDTO>('/api/hr/payroll/policy', req),

  getDeductions: () => http.get<PayrollDeductionDTO[]>('/api/hr/deductions'),
  createDeduction: (req: CreatePayrollDeductionRequest) => http.post<PayrollDeductionDTO>('/api/hr/deductions', req),
  deactivateDeduction: (id: number) => http.delete(`/api/hr/deductions/${id}`),

  getTerminations: () => http.get<TerminationDTO[]>('/api/hr/terminations'),
  previewTermination: (req: CreateTerminationRequest) => http.post<TerminationDTO>('/api/hr/terminations/preview', req),
  terminate: (req: CreateTerminationRequest) => http.post<TerminationDTO>('/api/hr/terminations', req),
  paySettlement: (id: number) => http.post<TerminationDTO>(`/api/hr/terminations/${id}/pay`),
  renderSettlement: (id: number) => http.getBlob(`/api/print/termination-settlement/${id}`),
  renderWorkCertificate: (id: number) => http.getBlob(`/api/print/work-certificate/${id}`),
};
