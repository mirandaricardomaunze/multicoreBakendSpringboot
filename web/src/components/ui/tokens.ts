/** Tons semânticos (cores de estado) e módulo actual — base partilhada do kit. */
import { useLocation } from 'react-router-dom';
import { MODULES } from '@/layout/modules';

/* ───────────────────────── Tons semânticos ───────────────────────── */

/** Famílias de KpiCardPalette / UIHelper (APPROVED_GREEN, PENDING_YELLOW, REJECTED_RED, ACCENT_*). */
export const TONES = {
  blue: { text: 'text-blue-600 dark:text-blue-400', soft: 'bg-blue-50 text-blue-700 ring-blue-600/20 dark:bg-blue-500/10 dark:text-blue-300 dark:ring-blue-400/30', dot: 'bg-blue-500', bar: 'bg-blue-500', row: 'bg-blue-500/[.05]', icon: 'bg-blue-500/10 text-blue-600 dark:text-blue-400' },
  green: { text: 'text-emerald-600 dark:text-emerald-400', soft: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20 dark:bg-emerald-500/10 dark:text-emerald-300 dark:ring-emerald-400/30', dot: 'bg-emerald-500', bar: 'bg-emerald-500', row: 'bg-emerald-500/[.06]', icon: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400' },
  red: { text: 'text-red-600 dark:text-red-400', soft: 'bg-red-50 text-red-700 ring-red-600/20 dark:bg-red-500/10 dark:text-red-300 dark:ring-red-400/30', dot: 'bg-red-500', bar: 'bg-red-500', row: 'bg-red-500/[.06]', icon: 'bg-red-500/10 text-red-600 dark:text-red-400' },
  amber: { text: 'text-amber-600 dark:text-amber-400', soft: 'bg-amber-50 text-amber-800 ring-amber-600/20 dark:bg-amber-500/10 dark:text-amber-300 dark:ring-amber-400/30', dot: 'bg-amber-500', bar: 'bg-amber-500', row: 'bg-amber-500/[.07]', icon: 'bg-amber-500/10 text-amber-600 dark:text-amber-400' },
  violet: { text: 'text-violet-600 dark:text-violet-400', soft: 'bg-violet-50 text-violet-700 ring-violet-600/20 dark:bg-violet-500/10 dark:text-violet-300 dark:ring-violet-400/30', dot: 'bg-violet-500', bar: 'bg-violet-500', row: 'bg-violet-500/[.05]', icon: 'bg-violet-500/10 text-violet-600 dark:text-violet-400' },
  cyan: { text: 'text-cyan-600 dark:text-cyan-400', soft: 'bg-cyan-50 text-cyan-700 ring-cyan-600/20 dark:bg-cyan-500/10 dark:text-cyan-300 dark:ring-cyan-400/30', dot: 'bg-cyan-500', bar: 'bg-cyan-500', row: 'bg-cyan-500/[.05]', icon: 'bg-cyan-500/10 text-cyan-600 dark:text-cyan-400' },
  orange: { text: 'text-orange-600 dark:text-orange-400', soft: 'bg-orange-50 text-orange-700 ring-orange-600/20 dark:bg-orange-500/10 dark:text-orange-300 dark:ring-orange-400/30', dot: 'bg-orange-500', bar: 'bg-orange-500', row: 'bg-orange-500/[.06]', icon: 'bg-orange-500/10 text-orange-600 dark:text-orange-400' },
  slate: { text: 'text-slate-600 dark:text-slate-300', soft: 'bg-slate-100 text-slate-700 ring-slate-500/20 dark:bg-slate-500/15 dark:text-slate-300 dark:ring-slate-400/30', dot: 'bg-slate-400', bar: 'bg-slate-300 dark:bg-slate-600', row: '', icon: 'bg-slate-500/10 text-slate-600 dark:text-slate-300' },
};
export type Tone = keyof typeof TONES;
export const toneOf = (t: string | undefined): Tone => (t && t in TONES ? (t as Tone) : 'slate');

/** Módulo da rota actual — dá cor e ícone aos cabeçalhos sem cada página repetir. */
export function useCurrentModule() {
  const { pathname } = useLocation();
  return MODULES[pathname.split('/')[1] || 'dashboard'];
}
