/** Espelha DataImportApiClient (Configurações › Importar dados). */
import { http } from '@/api/http';
import type { ImportCommitResultDTO, ImportPreviewDTO } from '@/contracts/generated';

const BASE = '/api/data-import/';

export const dataImportApi = {
  template: (entity: string) => http.getBlob(`${BASE}${entity}/template`, 'text/csv'),
  preview: (entity: string, content: Blob | ArrayBuffer) => http.postBytes<ImportPreviewDTO>(`${BASE}${entity}/preview`, content),
  commit: (entity: string, fileName: string | null, content: Blob | ArrayBuffer) =>
    http.postBytes<ImportCommitResultDTO>(`${BASE}${entity}/commit`, content, { query: { fileName: fileName ?? undefined } }),
};
