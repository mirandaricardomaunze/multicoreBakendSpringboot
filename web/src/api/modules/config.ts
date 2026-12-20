/**
 * Configurações — espelha DocumentConfigApiClient (colunas e modelo dos documentos).
 * O registo de auditoria geral usa `auditApi.getLogPage` de `./audit`.
 */
import { http } from '@/api/http';
import { useSession } from '@/auth/session';
import type { DocumentColumnsDTO, DocumentTemplateDTO, DocumentType } from '@/contracts/generated';

const companyId = () => useSession.getState().activeCompanyId ?? undefined;

export const documentConfigApi = {
  getColumns: (documentType: DocumentType) =>
    http.get<DocumentColumnsDTO>('/api/documents/columns', { query: { companyId: companyId(), documentType } }),
  save: (documentType: DocumentType, dto: DocumentColumnsDTO) =>
    http.put<DocumentColumnsDTO>('/api/documents/columns', dto, { query: { companyId: companyId(), documentType } }),
  getTemplate: (documentType: DocumentType) =>
    http.get<DocumentTemplateDTO>('/api/documents/template', { query: { companyId: companyId(), documentType } }),
  saveTemplate: (documentType: DocumentType, dto: DocumentTemplateDTO) =>
    http.put<DocumentTemplateDTO>('/api/documents/template', dto, { query: { companyId: companyId(), documentType } }),
  /** POST /api/documents/template/preview?companyId= → PDF */
  previewTemplate: (dto: DocumentTemplateDTO) =>
    http.postForBlob('/api/documents/template/preview', dto, 'application/pdf', { query: { companyId: companyId() } }),
};
