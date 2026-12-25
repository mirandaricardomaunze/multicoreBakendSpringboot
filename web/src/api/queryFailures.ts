/**
 * A read that fails on the server would otherwise leave an empty table that says "Sem registos.", as if there
 * were no data. Server errors (5xx) and an unreachable server raise one toast per query; 4xx answers stay with
 * the page, which knows whether a refusal is expected (a role without access, a missing record).
 */
import type { Query } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { ApiError, errorText } from './http';

export function isServerFailure(error: unknown): boolean {
  return error instanceof ApiError && (error.status === 0 || error.status >= 500);
}

export function reportQueryFailure(error: unknown, query: Pick<Query, 'queryHash'>): void {
  if (!isServerFailure(error)) return;
  // The query hash as id: retries and a second table on the same data do not stack toasts.
  toast.error(`Não foi possível carregar estes dados. ${errorText(error)}`, { id: `query:${query.queryHash}` });
}
