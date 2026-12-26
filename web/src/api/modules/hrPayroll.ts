/** Espelha desktop/client/HRPayrollApiClient.java (recibos, períodos, subsídios legais, retenções). */
import { http } from '@/api/http';
import type {
  BankPaymentFileDTO, CreatePayslipRequest, IrpsRegularizationRowDTO, PayrollCostDTO, PayrollLiabilityDTO, PayrollPeriodDTO, PayrollRunDTO,
  PayslipDTO, ThirteenthMonthDTO, TreasuryAccountDTO, VacationAllowanceDTO,
} from '@/contracts/generated';

export const hrPayrollApi = {
  getAllPayslips: () => http.get<PayslipDTO[]>('/api/hr/payslips'),
  createPayslip: (req: CreatePayslipRequest) => http.post<PayslipDTO>('/api/hr/payslips', req),
  processMonthlyPayroll: (year: number, month: number) => http.post<PayrollRunDTO>(`/api/hr/payslips/process/${year}/${month}`),
  markPayslipPaid: (id: number, financeAccountId?: number) =>
    http.post<PayslipDTO>(`/api/hr/payslips/${id}/mark-paid`, undefined, { query: { financeAccountId } }),
  treasuryAccounts: () => http.get<TreasuryAccountDTO[]>('/api/finance/accounts'),
  approvePayslip: (id: number) => http.post<PayslipDTO>(`/api/hr/payslips/${id}/approve`),
  cancelPayslip: (id: number) => http.post<PayslipDTO>(`/api/hr/payslips/${id}/cancel`),
  renderPayslip: (id: number) => http.getBlob(`/api/print/payslip/${id}`),

  getPayrollPeriods: () => http.get<PayrollPeriodDTO[]>('/api/hr/payroll/periods'),
  closePayrollPeriod: (year: number, month: number) => http.post<PayrollPeriodDTO>(`/api/hr/payroll/periods/${year}/${month}/close`),
  reopenPayrollPeriod: (year: number, month: number, reason: string) =>
    http.post<PayrollPeriodDTO>(`/api/hr/payroll/periods/${year}/${month}/reopen`, undefined, { query: { reason } }),
  getBankPaymentFile: (year: number, month: number) => http.get<BankPaymentFileDTO>(`/api/hr/payroll/bank-file/${year}/${month}`),

  getThirteenthMonth: (year: number) => http.get<ThirteenthMonthDTO>(`/api/hr/payroll/thirteenth-month/${year}`),
  payThirteenthMonth: (year: number) => http.post<ThirteenthMonthDTO>(`/api/hr/payroll/thirteenth-month/${year}/pay`),
  getVacationAllowance: (vacationId: number) => http.get<VacationAllowanceDTO>(`/api/hr/payroll/vacation-allowance/${vacationId}`),
  payVacationAllowance: (vacationId: number) => http.post<VacationAllowanceDTO>(`/api/hr/payroll/vacation-allowance/${vacationId}/pay`),

  getPayrollLiabilities: () => http.get<PayrollLiabilityDTO[]>('/api/hr/payroll/liabilities'),
  getPayrollLiabilityAlerts: () => http.get<PayrollLiabilityDTO[]>('/api/hr/payroll/liabilities/alerts'),
  deliverPayrollLiability: (id: number, reference?: string | null) =>
    http.post<PayrollLiabilityDTO>(`/api/hr/payroll/liabilities/${id}/deliver`, undefined,
      { query: { reference: reference && reference.trim() ? reference : undefined } }),
  accruePayrollLiabilities: (year: number, month: number) =>
    http.post<PayrollLiabilityDTO[]>(`/api/hr/payroll/liabilities/accrue/${year}/${month}`),
  getPayrollCost: (year: number, month: number) => http.get<PayrollCostDTO>(`/api/hr/payroll/cost/${year}/${month}`),

  getIrpsRegularization: () => http.get<IrpsRegularizationRowDTO[]>('/api/hr/irps-regularization'),
  approveIrpsRefunds: (payslipIds: number[]) =>
    http.post<IrpsRegularizationRowDTO[]>('/api/hr/irps-regularization/approve', { payslipIds }),
};
