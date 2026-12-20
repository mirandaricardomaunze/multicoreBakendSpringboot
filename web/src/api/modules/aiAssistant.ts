/** Espelha desktop/client/AiAssistantApiClient.java — assistente de gestão e documentos institucionais. */
import { http } from '@/api/http';
import type {
  AiAssistantRequest, AiAssistantResponse, AiDocumentReviewRequest, AiDocumentVersionDTO, AiManagedDocumentDTO,
  AiOperationalDraftRequest, AiOperationalDraftResponse, AiProfessionalDocumentRequest,
} from '@/contracts/generated';

const action = (id: number, name: string, body?: unknown) =>
  http.post<AiManagedDocumentDTO>(`/api/intelligence/documents/${id}/${name}`, body);

export const aiAssistantApi = {
  ask: (question: string) =>
    http.post<AiAssistantResponse>('/api/intelligence/management-assistant/ask', { question } satisfies AiAssistantRequest),
  renderReport: (response: AiAssistantResponse) =>
    http.postForBlob('/api/intelligence/management-assistant/report.pdf', response),
  renderDocument: (req: AiProfessionalDocumentRequest) =>
    http.postForBlob('/api/intelligence/management-assistant/document.pdf', req),
  prepareOperationalDraft: (request: string) =>
    http.post<AiOperationalDraftResponse>('/api/intelligence/management-assistant/operational-draft',
      { request } satisfies AiOperationalDraftRequest),
  saveDocument: (req: AiProfessionalDocumentRequest) => http.post<AiManagedDocumentDTO>('/api/intelligence/documents', req),
  searchDocuments: (query: string) => http.get<AiManagedDocumentDTO[]>(`/api/intelligence/documents?query=${encodeURIComponent(query ?? '')}`),
  documentVersions: (id: number) => http.get<AiDocumentVersionDTO[]>(`/api/intelligence/documents/${id}/versions`),
  createDocumentVersion: (id: number, req: AiProfessionalDocumentRequest) =>
    http.post<AiManagedDocumentDTO>(`/api/intelligence/documents/${id}/versions`, req),
  submitDocument: (id: number) => action(id, 'submit'),
  approveDocument: (id: number) => action(id, 'approve'),
  rejectDocument: (id: number, reason: string) => action(id, 'reject', { reason } satisfies AiDocumentReviewRequest),
  archiveDocument: (id: number) => action(id, 'archive'),
  getDocumentPdf: (id: number, version: number) =>
    http.getBlob(`/api/intelligence/documents/${id}/versions/${version}/document.pdf`),
};
