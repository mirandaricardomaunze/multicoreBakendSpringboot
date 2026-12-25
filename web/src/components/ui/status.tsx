/** Badges de estado e KPIs (KpiCard / faixa compacta). */
import { Children, isValidElement, type ReactNode } from 'react';
import { HiArrowTrendingDown, HiArrowTrendingUp, HiMinus } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { statusLabel, statusTone } from '@/lib/labels';
import { enumLabelOrNull } from '@/lib/enumLabels';
import { TONES, type Tone, toneOf } from './tokens';

export function Badge({ tone = 'slate', children, dot }: { tone?: Tone | string; children: ReactNode; dot?: boolean }) {
  const t = TONES[toneOf(tone)];
  return (
    <span className={cn('inline-flex max-w-full items-center gap-1.5 truncate rounded-full px-2 py-0.5 text-[11px] font-semibold ring-1 ring-inset', t.soft)}>
      {dot && <span className={cn('h-1.5 w-1.5 shrink-0 rounded-full', t.dot)} />}{typeof children === 'string' ? (enumLabelOrNull(children) ?? children) : children}
    </span>
  );
}
/** `label` overrides the generic text when a document has its own wording (a quotation is "Recusada", not "Rejeitado"). */
export function StatusBadge({ status, label }: { status?: string | null; label?: string }) {
  return <Badge tone={statusTone(status)} dot>{label ?? statusLabel(status)}</Badge>;
}

/* ───────────────────────── KPIs (KpiCard) ───────────────────────── */

export interface KpiCardProps {
  label: ReactNode; value: ReactNode; hint?: ReactNode; icon?: ReactNode; tone?: Tone | string;
  /** Pinta a faixa lateral com a cor do tom — só para alertas com valor (KFC-08). */
  alert?: boolean;
  onClick?: () => void; active?: boolean;
  /** Variante de painel (96 px) — só no Painel Inicial e fichas (KFC-05). */
  hero?: boolean;
  trend?: { value: number; label?: string };
}
export function KpiCard({ label, value, hint, icon, tone = 'blue', alert, onClick, active, hero, trend }: KpiCardProps) {
  const t = TONES[toneOf(tone)];
  const autoAlert = alert ?? ((tone === 'red' || tone === 'amber' || tone === 'orange') && !isZero(value));
  const Tag = onClick ? 'button' : 'div';
  return (
    <Tag type={onClick ? 'button' : undefined} onClick={onClick}
      className={cn('card group relative flex w-full min-w-0 items-center gap-3 overflow-hidden text-left transition',
        hero ? 'min-h-[96px] p-4' : 'min-h-[56px] px-3.5 py-2.5',
        onClick && 'cursor-pointer hover:-translate-y-px hover:shadow-lift', active && 'ring-2 ring-brand-500')}>
      <span className={cn('absolute inset-y-0 left-0 w-[3px]', autoAlert ? t.bar : 'bg-hairline')} />
      {icon && <span className={cn('kpi-icon flex shrink-0 items-center justify-center rounded-lg', hero ? 'h-11 w-11 [&>svg]:h-5 [&>svg]:w-5' : 'h-8 w-8 [&>svg]:h-4 [&>svg]:w-4', t.icon)}>{icon}</span>}
      <div className="min-w-0 flex-1">
        <div className="line-clamp-2 break-words text-[10.5px] font-semibold uppercase leading-tight tracking-wide text-muted sm:truncate sm:tracking-wider" title={typeof label === 'string' ? label : undefined}>{label}</div>
        {/* O valor nunca é cortado: tem prioridade sobre a dica (que encolhe) e, se não couber, passa para a linha seguinte. */}
        <div className="flex min-w-0 items-baseline gap-2">
          <span className={cn('max-w-full shrink-0 break-words font-bold leading-tight tabular text-fg', hero ? 'text-2xl' : 'text-base sm:text-[17px]')} title={typeof value === 'string' ? value : undefined}>{value}</span>
          {!hero && hint && <span className="hidden min-w-0 truncate text-xs text-muted xl:inline" title={typeof hint === 'string' ? hint : undefined}>{hint}</span>}
        </div>
        {(hero && hint) && <div className="truncate text-xs text-muted" title={typeof hint === 'string' ? hint : undefined}>{hint}</div>}
        {!hero && hint && <div className="truncate text-xs text-muted xl:hidden" title={typeof hint === 'string' ? hint : undefined}>{hint}</div>}
        {trend && (
          <div className={cn('mt-0.5 flex items-center gap-1 text-xs font-semibold tabular', trend.value > 0 ? 'text-emerald-600' : trend.value < 0 ? 'text-red-600' : 'text-muted')}>
            {trend.value > 0 ? <HiArrowTrendingUp className="h-3.5 w-3.5" aria-label="subiu" /> : trend.value < 0 ? <HiArrowTrendingDown className="h-3.5 w-3.5" aria-label="desceu" /> : <HiMinus className="h-3.5 w-3.5" aria-label="igual" />} {Math.abs(trend.value).toFixed(1).replace('.', ',')}% {trend.label}
          </div>
        )}
      </div>
    </Tag>
  );
}
function isZero(v: ReactNode) {
  if (typeof v === 'number') return v === 0;
  if (typeof v === 'string') return /^[\s0,.\-—MT%]*$/.test(v) && !/[1-9]/.test(v);
  return false;
}
/** Faixa de KPIs (KpiCard.createGrid) — ou painel (`hero`, createHeroGrid). Adapta colunas ao número de cartões. */
export function KpiGrid({ children, hero, className }: { children: ReactNode; hero?: boolean; className?: string }) {
  const n = Children.toArray(children).filter(isValidElement).length;
  // One row from 768 px up (test report 2026-12-25: two rows of cards pushed the table down). With five or more
  // cards the icons wait for 1280 px, so the values keep their room.
  const cols = n <= 2 ? 'sm:grid-cols-2' : n === 3 ? 'sm:grid-cols-3' : n === 4 ? 'sm:grid-cols-2 md:grid-cols-4' : n === 5 ? 'sm:grid-cols-3 md:grid-cols-5' : 'sm:grid-cols-3 md:grid-cols-6';
  return <div className={cn('mb-3 grid grid-cols-2 gap-2.5', hero && 'gap-3', cols, n === 1 && 'grid-cols-1', n >= 5 && !hero && '[&_.kpi-icon]:hidden xl:[&_.kpi-icon]:flex', className)}>{children}</div>;
}
