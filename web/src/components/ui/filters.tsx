/** Barra de filtros numa linha (TableFilter) e período canónico. */
import { type ReactNode } from 'react';
import { HiOutlineCalendarDays } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { Input, Select } from './fields';
import { PERIOD_OPTIONS, type PeriodCode as Period } from '@/lib/period';

/* ───────────────────────── Filtros (TableFilter) ───────────────────────── */

/** Barra de filtros numa só linha que quebra em ecrãs estreitos (SingleRowFilterLayout). */
export function FilterBar({ children, actions, className }: { children?: ReactNode; actions?: ReactNode; className?: string }) {
  return (
    <div className={cn('grid grid-cols-2 items-end gap-2 sm:flex sm:flex-wrap [&>.search-field]:col-span-2 [&>input:not([type=date]):not([type=number]):not([type=checkbox])]:col-span-2 [&>*]:min-w-0', className)}>
      {children}
      {actions && <div className="btn-collapse col-span-2 flex flex-wrap items-end gap-2 sm:ml-auto">{actions}</div>}
    </div>
  );
}

/** "De" and "Até" dates kept side by side, so a wrapping filter bar never splits the period over two lines. */
export function DateRangeFields({ from, to, onFrom, onTo }: { from: string; to: string; onFrom: (v: string) => void; onTo: (v: string) => void }) {
  return (
    <div className="col-span-2 flex items-end gap-2">
      <Input type="date" label="De" value={from} onChange={(e) => onFrom(e.target.value)} containerClassName="min-w-0 flex-1 sm:w-40 sm:flex-none" />
      <Input type="date" label="Até" value={to} onChange={(e) => onTo(e.target.value)} containerClassName="min-w-0 flex-1 sm:w-40 sm:flex-none" />
    </div>
  );
}

/** Período canónico — reexportado de lib/period para as páginas que o usam com o PeriodSelect. */
export { PERIOD_OPTIONS, periodRange, type PeriodCode as Period } from '@/lib/period';
export function PeriodSelect({ value, onChange, label }: { value: Period; onChange: (p: Period) => void; label?: string }) {
  return (
    <div className="relative">
      <Select label={label} value={value} onChange={(e) => onChange(e.target.value as Period)} options={PERIOD_OPTIONS} className="pl-8" />
      <HiOutlineCalendarDays className={cn('pointer-events-none absolute left-2.5 h-4 w-4 text-muted', label ? 'bottom-[11px]' : 'top-1/2 -translate-y-1/2')} />
    </div>
  );
}
