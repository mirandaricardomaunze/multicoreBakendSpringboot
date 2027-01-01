/**
 * Shared choice controls: picking a file, ticking a table row, choosing one option of a few, and selectable cards.
 * Screens use these instead of a raw <input>/<button>, so every one looks and behaves the same (harness UI-16).
 */
import { useRef, type ReactNode } from 'react';
import { cn } from '@/lib/cn';
import { Button, type ButtonProps } from './button';

/** A button that opens the file chooser; the chosen file goes to onFile and the chooser is reset (the same file can be picked again). */
export function FileButton({ accept, onFile, children, ...button }: Omit<ButtonProps, 'onClick'> & { accept: string; onFile: (file: File | undefined) => void }) {
  const input = useRef<HTMLInputElement>(null);
  return (
    <>
      <Button {...button} onClick={() => input.current?.click()}>{children}</Button>
      <input ref={input} type="file" accept={accept} className="hidden" tabIndex={-1} aria-hidden
        onChange={(e) => { onFile(e.target.files?.[0]); e.target.value = ''; }} />
    </>
  );
}

/** A checkbox without a visible label, for a table row or cell; label is what a screen reader says. Without onChange it only shows. */
export function RowCheckbox({ checked, onChange, label, disabled, title }: { checked: boolean; onChange?: (checked: boolean) => void; label: string; disabled?: boolean; title?: string }) {
  return (
    <input type="checkbox" aria-label={label} title={title} checked={checked} disabled={disabled} readOnly={!onChange}
      onChange={onChange ? (e) => onChange(e.target.checked) : undefined}
      className="h-4 w-4 cursor-pointer rounded border-line text-brand-600 focus:ring-2 focus:ring-brand-500/30 disabled:cursor-not-allowed disabled:opacity-60" />
  );
}

export interface SegmentedOption<T> { value: T; label: ReactNode; title?: string }

const SEGMENT_SIZE = { sm: 'px-3 py-1.5 text-sm font-medium', md: 'px-4 py-2 text-sm font-semibold', lg: 'h-12 px-4 text-sm font-semibold' } as const;
const SEGMENT_ON = {
  soft: 'bg-brand-50 text-brand-700 dark:bg-brand-900/40 dark:text-brand-100',
  solid: 'bg-brand-600 text-white',
} as const;

/** One option of a few, side by side (period, view, filter). soft for filters, solid for the main switch of a screen. */
export function Segmented<T extends string | number | boolean>({ options, value, onChange, size = 'sm', tone = 'soft', label, className }: {
  options: ReadonlyArray<SegmentedOption<T>>; value: T; onChange: (value: T) => void;
  size?: keyof typeof SEGMENT_SIZE; tone?: keyof typeof SEGMENT_ON; label?: string; className?: string;
}) {
  return (
    <div role="radiogroup" aria-label={label}
      className={cn('inline-flex max-w-full overflow-x-auto rounded-lg border border-hairline bg-surface [scrollbar-width:none]', className)}>
      {options.map((o) => {
        const on = o.value === value;
        return (
          <button key={String(o.value)} type="button" role="radio" aria-checked={on} title={on ? undefined : o.title} onClick={() => onChange(o.value)}
            className={cn('inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap transition-colors', SEGMENT_SIZE[size],
              on ? SEGMENT_ON[tone] : 'text-slate-600 hover:bg-slate-50 dark:text-slate-300 dark:hover:bg-slate-800')}>
            {o.label}
          </button>
        );
      })}
    </div>
  );
}

/** A selectable card (profile, payment method): the whole card is the button and shows whether it is chosen. */
export function ChoiceTile({ selected, onClick, children, className, disabled, title }: {
  selected: boolean; onClick: () => void; children: ReactNode; className?: string; disabled?: boolean; title?: string;
}) {
  return (
    <button type="button" aria-pressed={selected} disabled={disabled} title={title} onClick={onClick}
      className={cn('rounded-xl border-2 text-left transition-colors disabled:cursor-not-allowed disabled:opacity-60',
        selected ? 'border-brand-600' : 'border-hairline bg-surface hover:border-slate-300', className)}>
      {children}
    </button>
  );
}

/** A card that opens a screen when clicked (dashboard figures). */
export function LinkCard({ onClick, title, children }: { onClick: () => void; title: string; children: ReactNode }) {
  return <button type="button" title={title} onClick={onClick} className="text-left transition-transform hover:-translate-y-0.5">{children}</button>;
}
