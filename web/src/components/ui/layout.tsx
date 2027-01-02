/** Estrutura de página e formulário: Card, PageHeader, Section, FormGrid, FormSection, DetailList, Kbd, Logo. */
import { type ReactNode } from 'react';
import { cn } from '@/lib/cn';
import { enumLabelOrNull } from '@/lib/enumLabels';
import { TONES, type Tone, useCurrentModule } from './tokens';

/* ───────────────────────── Estrutura ───────────────────────── */

export function Card({ title, actions, children, className, bodyClassName, icon, subtitle, footer, tone }: {
  title?: ReactNode; actions?: ReactNode; children: ReactNode; className?: string; bodyClassName?: string; icon?: ReactNode; subtitle?: ReactNode; footer?: ReactNode; tone?: Tone;
}) {
  return (
    <section className={cn('card min-w-0', className)}>
      {(title || actions) && (
        <header className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 border-b border-hairline px-4 py-3">
          <div className="flex min-w-0 items-center gap-2.5">
            {icon && <span className={cn('flex h-8 w-8 shrink-0 items-center justify-center rounded-lg [&>svg]:h-4 [&>svg]:w-4', TONES[tone ?? 'blue'].icon)}>{icon}</span>}
            <div className="min-w-0">
              <h3 className="truncate text-sm font-semibold text-fg">{title}</h3>
              {subtitle && <p className="truncate text-xs text-muted">{subtitle}</p>}
            </div>
          </div>
          {actions && <div className="btn-collapse flex flex-wrap items-center gap-2">{actions}</div>}
        </header>
      )}
      <div className={cn('p-4', bodyClassName)}>{children}</div>
      {footer && <footer className="flex flex-wrap items-center justify-between gap-2 border-t border-hairline px-4 py-2.5 text-xs text-muted">{footer}</footer>}
    </section>
  );
}

/**
 * Cabeçalho de página com badge do módulo (cor de UIHelper.MODULE_*) — até três acções globais.
 * Compact so the table or form starts high on a short window; the subtitle is dropped below 700 px of height.
 */
export function PageHeader({ title, subtitle, actions, icon, color }: { title: ReactNode; subtitle?: ReactNode; actions?: ReactNode; icon?: ReactNode; color?: string }) {
  const mod = useCurrentModule();
  const c = color ?? mod?.color ?? '#3b82f6';
  const ic = icon ?? mod?.icon;
  return (
    <div className="mb-3 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
      <div className="flex min-w-0 items-center gap-3">
        {ic && (
          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl text-white shadow-sm [&>svg]:h-5 [&>svg]:w-5"
            style={{ background: `linear-gradient(135deg, ${c}, ${c}cc)`, boxShadow: `0 6px 16px -6px ${c}99` }}>
            {ic}
          </div>
        )}
        <div className="min-w-0">
          <h1 className="truncate text-lg font-bold leading-tight tracking-tight text-fg">{title}</h1>
          {subtitle && <p className="truncate text-xs text-muted [@media(max-height:700px)]:hidden">{subtitle}</p>}
        </div>
      </div>
      {actions && <div className="btn-collapse flex flex-wrap items-center gap-2 sm:justify-end">{actions}</div>}
    </div>
  );
}

export function Section({ title, description, children, actions }: { title: ReactNode; description?: ReactNode; children: ReactNode; actions?: ReactNode }) {
  return (
    <section className="space-y-3">
      <div className="flex flex-wrap items-end justify-between gap-2">
        <div><h2 className="text-sm font-semibold text-fg">{title}</h2>{description && <p className="text-xs text-muted">{description}</p>}</div>
        {actions && <div className="btn-collapse flex flex-wrap gap-2">{actions}</div>}
      </div>
      {children}
    </section>
  );
}

/**
 * Grelha canónica de formulário (WEB_UI_CONSISTENCY_SPEC §6): colunas de largura igual que se ajustam ao espaço,
 * a mesma em modais, cartões e páginas. Um campo que deve ocupar a linha inteira leva containerClassName="field-full".
 */
export function FormGrid({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('form-flow', className)}>{children}</div>;
}

export function FormSection({ title, children, description }: { title: ReactNode; children: ReactNode; description?: ReactNode }) {
  return (
    <fieldset className="space-y-3 border-t border-hairline pt-4 first:border-0 first:pt-0">
      <legend className="sr-only">{title}</legend>
      <div><h4 className="text-xs font-bold uppercase tracking-wider text-muted">{title}</h4>{description && <p className="text-xs text-muted">{description}</p>}</div>
      {children}
    </fieldset>
  );
}

export function DetailList({ items, cols = 2 }: { items: Array<[ReactNode, ReactNode]>; cols?: 1 | 2 | 3 }) {
  return (
    // Columns follow the room there is (a small dialog gets one), so a value never splits in the middle.
    <dl className={cn('grid grid-cols-1 gap-x-6 text-sm', cols === 2 && 'grid-cols-[repeat(auto-fit,minmax(min(100%,max(15rem,calc(50%-1.5rem))),1fr))]', cols === 3 && 'grid-cols-[repeat(auto-fit,minmax(min(100%,max(15rem,calc(33.3%-1.5rem))),1fr))]')}>
      {items.map(([k, v], i) => (
        <div key={i} className="flex min-w-0 items-baseline justify-between gap-3 border-b border-dashed border-hairline py-2">
          <dt className="max-w-[50%] shrink-0 text-muted">{k}</dt><dd className="min-w-0 break-words text-right font-medium text-fg">{typeof v === 'string' ? (enumLabelOrNull(v) ?? v) : (v ?? '—')}</dd>
        </div>
      ))}
    </dl>
  );
}

/** Tecla de atalho (POS_QUICK_TENDER_AND_KEYBADGE_SPEC). */
export function Kbd({ children }: { children: ReactNode }) {
  return <kbd className="inline-flex h-5 min-w-[20px] items-center justify-center rounded border border-outline bg-chrome-fill px-1 font-mono text-[10px] font-semibold text-chrome-soft">{children}</kbd>;
}

/* ───────────────────────── Marca ───────────────────────── */

/** Emblema Multicore (o mesmo do programa da loja e do Portal do Gestor). */
export function Logo({ size = 32, className }: { size?: number; className?: string }) {
  return <img src="/logo.svg" alt="Multicore" width={size} height={size} draggable={false} className={cn('shrink-0 select-none drop-shadow-sm', className)} style={{ width: size, height: size }} />;
}
