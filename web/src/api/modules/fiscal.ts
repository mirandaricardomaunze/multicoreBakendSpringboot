/** Espelha desktop/client/FiscalApiClient.java (/api/fiscal + impressões fiscais /api/print). */
import { http } from '@/api/http';
import type {
  CreateTaxRateRequest, CreateWithholdingRequest, FiscalSalesExportDTO, IvaSummaryDTO, PayrollFiscalSummaryDTO,
  SaftValidationResult, TaxRateDTO, WithholdingRecordDTO,
} from '@/contracts/generated';

/** O desktop só envia previousCredit quando > 0. */
const credit = (v?: number | null) => (v != null && v > 0 ? String(v) : undefined);

export const fiscalApi = {
  fiscalSummary: (year: number, month: number) => http.get<PayrollFiscalSummaryDTO>(`/api/fiscal/payroll/${year}/${month}`),
  ivaSummary: (companyId: number, year: number, month: number, previousCredit?: number | null) =>
    http.get<IvaSummaryDTO>('/api/fiscal/iva-summary', { query: { companyId, year, month, previousCredit: credit(previousCredit) } }),

  getAllTaxRates: () => http.get<TaxRateDTO[]>('/api/fiscal/tax-rates'),
  createTaxRate: (req: CreateTaxRateRequest) => http.post<TaxRateDTO>('/api/fiscal/tax-rates', req),
  updateTaxRate: (id: number, req: CreateTaxRateRequest) => http.put<TaxRateDTO>(`/api/fiscal/tax-rates/${id}`, req),
  deactivateTaxRate: (id: number) => http.post(`/api/fiscal/tax-rates/${id}/deactivate`),
  activateTaxRate: (id: number) => http.post(`/api/fiscal/tax-rates/${id}/activate`),

  getWithholdings: (companyId: number) => http.get<WithholdingRecordDTO[]>('/api/fiscal/withholdings', { query: { companyId } }),
  createWithholding: (req: CreateWithholdingRequest) => http.post<WithholdingRecordDTO>('/api/fiscal/withholdings', req),
  deliverWithholding: (id: number) => http.post<WithholdingRecordDTO>(`/api/fiscal/withholdings/${id}/deliver`),
  deleteWithholding: (id: number) => http.delete(`/api/fiscal/withholdings/${id}`),

  exportSaft: (companyId: number, from: string, to: string) =>
    http.get<FiscalSalesExportDTO>('/api/fiscal/saft/export', { query: { companyId, from, to } }),
  validateSaft: (companyId: number, from: string, to: string) =>
    http.get<SaftValidationResult>('/api/fiscal/saft/validate', { query: { companyId, from, to } }),

  renderIvaDeclaration: (companyId: number, year: number, month: number, previousCredit?: number | null) =>
    http.getBlob('/api/print/iva-declaration', 'application/pdf', { query: { companyId, year, month, previousCredit: credit(previousCredit) } }),
  renderPayrollFiscalMap: (companyId: number, year: number, month: number) =>
    http.getBlob('/api/print/payroll-fiscal-map', 'application/pdf', { query: { companyId, year, month } }),
};
