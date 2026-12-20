/**
 * Chamadas de outros clientes do desktop que o painel de RH usa:
 *  - AccountingApiClient.listCostCenters (CostCenterCombo da nota de despesa);
 *  - PrintApiClient.getPrintStatus / reprint (SensitivePrintCoordinator: recibos, contratos, acertos, certificados).
 */
import { http } from '@/api/http';
import type { CostCenterDTO, DocumentPrintStatusDTO, ReprintAuthorizationRequest, SensitiveDocumentType } from '@/contracts/generated';

export const hrSupportApi = {
  listCostCenters: () => http.get<CostCenterDTO[]>('/api/accounting/cost-centers'),
  getPrintStatus: (type: SensitiveDocumentType, documentId: number) =>
    http.get<DocumentPrintStatusDTO>(`/api/print/status/${type}/${documentId}`),
  reprint: (type: SensitiveDocumentType, documentId: number, req: ReprintAuthorizationRequest) =>
    http.postForBlob(`/api/print/${type}/${documentId}/reprint`, req),
};
