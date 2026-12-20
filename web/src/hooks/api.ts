/**
 * Atalhos TanStack Query para as páginas.
 *
 *   const q = useApi(['comercial', 'invoices', filtros], () => http.get<X[]>('/api/...'));
 *   const m = useAction((body: Req) => http.post('/api/...', body), { success: 'Guardado.', invalidate: [['comercial']] });
 *
 * As chaves de cache são sempre prefixadas pela empresa activa: trocar de empresa nunca mostra dados da anterior.
 */
import { useMutation, useQuery, useQueryClient, type QueryKey, type UseQueryOptions } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { errorText } from '@/api/http';
import { useSession } from '@/auth/session';

export function useCompanyKey() {
  return useSession((s) => s.activeCompanyId ?? 0);
}

export function useApi<T>(key: QueryKey, fn: () => Promise<T>, options?: Omit<UseQueryOptions<T, Error, T, QueryKey>, 'queryKey' | 'queryFn'>) {
  const company = useCompanyKey();
  return useQuery<T, Error, T, QueryKey>({ queryKey: [company, ...key], queryFn: fn, ...options });
}

export interface ActionOptions<R> {
  /** Mensagem de sucesso (ou função do resultado). */
  success?: string | ((r: R) => string);
  /** Prefixos de chaves a invalidar (sem a empresa — é acrescentada). */
  invalidate?: QueryKey[];
  onSuccess?: (r: R) => void;
  /** Por omissão mostra o erro num toast. */
  silentError?: boolean;
}

export function useAction<V = void, R = unknown>(fn: (vars: V) => Promise<R>, opts: ActionOptions<R> = {}) {
  const qc = useQueryClient();
  const company = useCompanyKey();
  return useMutation<R, Error, V>({
    mutationFn: fn,
    onSuccess: (r) => {
      opts.invalidate?.forEach((k) => qc.invalidateQueries({ queryKey: [company, ...k] }));
      if (opts.success) toast.success(typeof opts.success === 'function' ? opts.success(r) : opts.success);
      opts.onSuccess?.(r);
    },
    onError: (e) => { if (!opts.silentError) toast.error(errorText(e)); },
  });
}
