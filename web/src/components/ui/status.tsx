/** Badges de estado e KPIs (KpiCard / faixa compacta). */
import { Children, isValidElement, type ReactNode } from 'react';
import { HiArrowTrendingDown, HiArrowTrendingUp, HiMinus } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { fitText, fitWord } from '@/lib/fitText';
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
/**
 * Colour of each KPI card (WEB_UI_CONSISTENCY_SPEC §7, owner's request 2027-01-01): a soft background in the metric's
 * colour, a solid icon tile, label and side stripe in the same colour, so the panel reads by colour. An alert with a
 * value (red, amber, orange) also gets an outline. Classes are written out in full so Tailwind generates them.
 */
const KPI_SKIN: Record<Tone, { card: string; tile: string; label: string; bar: string; ring: string }> = {
  blue: {
    card: 'border-blue-200/80 bg-gradient-to-br from-blue-50 via-surface to-surface dark:border-blue-400/20 dark:from-blue-500/[.12]',
    tile: 'bg-gradient-to-br from-blue-500 to-blue-600 text-white shadow-md shadow-blue-500/25',
    label: 'text-blue-700 dark:text-blue-300', bar: 'bg-blue-500', ring: 'ring-1 ring-blue-500/50',
  },
  green: {
    card: 'border-emerald-200/80 bg-gradient-to-br from-emerald-50 via-surface to-surface dark:border-emerald-400/20 dark:from-emerald-500/[.12]',
    tile: 'bg-gradient-to-br from-emerald-500 to-emerald-600 text-white shadow-md shadow-emerald-500/25',
    label: 'text-emerald-700 dark:text-emerald-300', bar: 'bg-emerald-500', ring: 'ring-1 ring-emerald-500/50',
  },
  red: {
    card: 'border-red-200/80 bg-gradient-to-br from-red-50 via-surface to-surface dark:border-red-400/20 dark:from-red-500/[.12]',
    tile: 'bg-gradient-to-br from-red-500 to-red-600 text-white shadow-md shadow-red-500/25',
    label: 'text-red-700 dark:text-red-300', bar: 'bg-red-500', ring: 'ring-1 ring-red-500/50',
  },
  amber: {
    card: 'border-amber-200/80 bg-gradient-to-br from-amber-50 via-surface to-surface dark:border-amber-400/20 dark:from-amber-500/[.12]',
    tile: 'bg-gradient-to-br from-amber-500 to-amber-600 text-white shadow-md shadow-amber-500/25',
    label: 'text-amber-700 dark:text-amber-300', bar: 'bg-amber-500', ring: 'ring-1 ring-amber-500/50',
  },
  violet: {
    card: 'border-violet-200/80 bg-gradient-to-br from-violet-50 via-surface to-surface dark:border-violet-400/20 dark:from-violet-500/[.12]',
    tile: 'bg-gradient-to-br from-violet-500 to-violet-600 text-white shadow-md shadow-violet-500/25',
    label: 'text-violet-700 dark:text-violet-300', bar: 'bg-violet-500', ring: 'ring-1 ring-violet-500/50',
  },
  cyan: {
    card: 'border-cyan-200/80 bg-gradient-to-br from-cyan-50 via-surface to-surface dark:border-cyan-400/20 dark:from-cyan-500/[.12]',
    tile: 'bg-gradient-to-br from-cyan-500 to-cyan-600 text-white shadow-md shadow-cyan-500/25',
    label: 'text-cyan-700 dark:text-cyan-300', bar: 'bg-cyan-500', ring: 'ring-1 ring-cyan-500/50',
  },
  orange: {
    card: 'border-orange-200/80 bg-gradient-to-br from-orange-50 via-surface to-surface dark:border-orange-400/20 dark:from-orange-500/[.12]',
    tile: 'bg-gradient-to-br from-orange-500 to-orange-600 text-white shadow-md shadow-orange-500/25',
    label: 'text-orange-700 dark:text-orange-300', bar: 'bg-orange-500', ring: 'ring-1 ring-orange-500/50',
  },
  slate: {
    card: 'border-slate-200/80 bg-gradient-to-br from-slate-50 via-surface to-surface dark:border-slate-400/20 dark:from-slate-500/[.12]',
    tile: 'bg-gradient-to-br from-slate-500 to-slate-700 text-white shadow-md shadow-slate-500/25',
    label: 'text-slate-700 dark:text-slate-300', bar: 'bg-slate-500', ring: 'ring-1 ring-slate-500/50',
  },
};

export function KpiCard({ label, value, hint, icon, tone = 'blue', alert, onClick, active, hero, trend }: KpiCardProps) {
  const k = KPI_SKIN[toneOf(tone)];
  const autoAlert = alert ?? ((tone === 'red' || tone === 'amber' || tone === 'orange') && !isZero(value));
  const Tag = onClick ? 'button' : 'div';
  const valueText = isValidElement<{ children?: ReactNode }>(value) ? value.props.children : value;
  const tip = (v: ReactNode) => (typeof v === 'string' ? v : undefined);
  return (
    <Tag type={onClick ? 'button' : undefined} onClick={onClick}
      className={cn('card group relative flex w-full min-w-0 flex-col items-start gap-2 overflow-hidden text-left transition sm:flex-row sm:items-center sm:gap-3', k.card,
        // Tall enough for label, value and hint to show whole (up to two lines each), with no ellipsis.
        hero ? 'min-h-[104px] p-4' : 'min-h-[84px] py-3 pl-4 pr-3',
        autoAlert && k.ring, onClick && 'cursor-pointer hover:-translate-y-px hover:shadow-lift', active && 'ring-2 ring-brand-500')}>
      <span className={cn('absolute inset-y-0 left-0 w-1', k.bar)} />
      {icon && <span className={cn('kpi-icon flex shrink-0 items-center justify-center rounded-xl', hero ? 'h-12 w-12 [&>svg]:h-6 [&>svg]:w-6' : 'h-10 w-10 [&>svg]:h-5 [&>svg]:w-5', k.tile)}>{icon}</span>}
      <div className="w-full min-w-0 flex-1 space-y-0.5 [container-type:inline-size] sm:w-auto">
        <div className={cn('line-clamp-2 hyphens-auto break-words text-[11px] font-bold uppercase leading-tight tracking-wide', k.label)} style={fitWord(label, '11px')} title={tip(label)}>{label}</div>
        {/* The value is never cut: it shrinks to fit the card and only then wraps to the next line. */}
        <div className={cn('break-words font-bold leading-tight tabular text-fg', hero ? 'text-2xl' : 'text-lg')} style={fitText(valueText, hero ? '1.5rem' : '1.125rem')} title={tip(value)}>{value}</div>
        {hint && <div className="line-clamp-2 break-words text-xs leading-snug text-muted" title={tip(hint)}>{hint}</div>}
        {trend && (
          <div className={cn('flex items-center gap-1 text-xs font-semibold tabular', trend.value > 0 ? 'text-emerald-600' : trend.value < 0 ? 'text-red-600' : 'text-muted')}>
            {trend.value > 0 ? <HiArrowTrendingUp className="h-3.5 w-3.5" aria-label="subiu" /> : trend.value < 0 ? <HiArrowTrendingDown className="h-3.5 w-3.5" aria-label="desceu" /> : <HiMinus className="h-3.5 w-3.5" aria-label="igual" />} {Math.abs(trend.value).toFixed(1).replace('.', ',')}% {trend.label}
          </div>
        )}
      </div>
    </Tag>
  );
}
/**
 * Small KPI for a busy screen (POS, owner's request 2027-01-01): label and value in the metric's colour on one small
 * tile, several side by side even on a phone. Same colours as KpiCard.
 */
export function KpiMini({ label, value, tone = 'blue', icon, title }: { label: ReactNode; value: ReactNode; tone?: Tone | string; icon?: ReactNode; title?: string }) {
  const k = KPI_SKIN[toneOf(tone)];
  return (
    <div title={title} className={cn('card relative min-w-0 overflow-hidden py-2 pl-3 pr-2 [container-type:inline-size]', k.card)}>
      <span className={cn('absolute inset-y-0 left-0 w-1', k.bar)} />
      <div className={cn('flex items-center gap-1 truncate text-[10px] font-bold uppercase tracking-wide', k.label)}>
        {icon && <span className="shrink-0 [&>svg]:h-3.5 [&>svg]:w-3.5">{icon}</span>}<span className="truncate">{label}</span>
      </div>
      <div className="truncate text-[15px] font-bold leading-tight tabular text-fg sm:text-base" style={fitText(value, '1rem')} title={typeof value === 'string' ? value : undefined}>{value}</div>
    </div>
  );
}
/** Row of KpiMini: always side by side, even on a phone (they are small on purpose). Of three, the middle one is the amount and gets more room. */
export function KpiMiniRow({ children }: { children: ReactNode }) {
  const n = Children.toArray(children).filter(isValidElement).length;
  return <div className={cn('mb-3 grid gap-2', n <= 2 ? 'grid-cols-2' : n === 3 ? 'grid-cols-[minmax(0,2fr)_minmax(0,3fr)_minmax(0,2fr)]' : 'grid-cols-2 sm:grid-cols-4')}>{children}</div>;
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
