/** Espelha desktop/client/MovimentosApiClient.java */
import { http } from '@/api/http';
import type { MovimentoDTO } from '@/contracts/generated';
import { activeCompanyId } from './comercialCore';

export const comercialMovimentosApi = {
  listar: (query: string, from: string | null, to: string | null) =>
    http.get<MovimentoDTO[]>('/api/movimentos', {
      query: { companyId: activeCompanyId(), query: query.trim() || undefined, from: from || undefined, to: to || undefined },
    }),
};
