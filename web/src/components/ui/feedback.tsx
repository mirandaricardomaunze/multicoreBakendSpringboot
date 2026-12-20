/** Estados de carregamento, vazio, erro e avisos. */
import { type ReactNode } from 'react';
import { HiOutlineInbox, HiOutlineExclamationTriangle, HiArrowPath } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { TONES, type Tone } from './tokens';
import { Button } from './button';

/* ───────────────────────── Feedback ───────────────────────── */

export function Spinner({ className }: { className?: string }) {
  return <svg className={cn('h-5 w-5 animate-spin', className)} viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" strokeOpacity=".2" strokeWidth="3" /><path d="M22 12a10 10 0 0 1-10 10" stroke="currentColor" strokeWidth="3" strokeLinecap="round" /></svg>;
}
export function Skeleton({ className }: { className?: string }) {
  return <div className={cn('animate-pulse rounded-md bg-chrome-fill', className)} />;
}
export function Loading({ label = 'A carregar…', rows }: { label?: string; rows?: number }) {
  if (rows) return <div className="space-y-2 p-4">{Array.from({ length: rows }, (_, i) => <Skeleton key={i} className="h-row w-full" />)}</div>;
  return <div className="flex items-center justify-center gap-2.5 py-14 text-sm text-muted"><Spinner className="h-5 w-5 text-brand-500" /> {label}</div>;
}
export function EmptyState({ title = 'Sem registos.', description, action, icon }: { title?: ReactNode; description?: ReactNode; action?: ReactNode; icon?: ReactNode }) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 px-4 py-12 text-center">
      <div className="mb-1 flex h-12 w-12 items-center justify-center rounded-2xl bg-chrome-fill text-muted [&>svg]:h-6 [&>svg]:w-6">{icon ?? <HiOutlineInbox />}</div>
      <div className="text-sm font-semibold text-fg">{title}</div>
      {description && <div className="max-w-md text-xs text-muted">{description}</div>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  );
}
/** Banner contextual (InlineFeedbackPanel) — fica no módulo e oferece "Tentar novamente". */
export function ErrorState({ error, onRetry, title = 'Não foi possível concluir' }: { error: unknown; onRetry?: () => void; title?: string }) {
  const msg = error instanceof Error ? error.message : String(error ?? 'Erro');
  return (
    <div role="alert" className="flex flex-col gap-3 rounded-card border border-red-200 bg-red-50/80 p-4 sm:flex-row sm:items-center dark:border-red-500/30 dark:bg-red-500/10">
      <HiOutlineExclamationTriangle className="h-6 w-6 shrink-0 text-red-500" />
      <div className="min-w-0 flex-1">
        <div className="text-sm font-semibold text-red-800 dark:text-red-200">{title}</div>
        <div className="whitespace-pre-line text-sm text-red-700 dark:text-red-300">{msg}</div>
      </div>
      {onRetry && <Button size="sm" variant="outline" icon={<HiArrowPath />} onClick={onRetry}>Tentar novamente</Button>}
    </div>
  );
}
export function Banner({ tone = 'blue', title, children, action, icon }: { tone?: Tone; title?: ReactNode; children?: ReactNode; action?: ReactNode; icon?: ReactNode }) {
  const t = TONES[tone];
  return (
    <div className={cn('mb-4 flex flex-col gap-2 rounded-card p-3.5 ring-1 ring-inset sm:flex-row sm:items-center', t.soft)}>
      {icon && <span className="flex shrink-0 [&>svg]:h-5 [&>svg]:w-5">{icon}</span>}
      <div className="min-w-0 flex-1 text-sm">{title && <div className="font-semibold">{title}</div>}{children}</div>
      {action}
    </div>
  );
}

/** Mostra loading/erro de uma query e só renderiza os filhos com dados. */
export function QueryState<T>({ query, children, empty }: { query: { data: T | undefined; isLoading: boolean; error: unknown; refetch: () => unknown }; children: (data: T) => ReactNode; empty?: ReactNode }) {
  if (query.isLoading) return <Loading />;
  if (query.error) return <ErrorState error={query.error} onRetry={() => query.refetch()} />;
  if (query.data === undefined || query.data === null) return <>{empty ?? <EmptyState />}</>;
  return <>{children(query.data)}</>;
}

