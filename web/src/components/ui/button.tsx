/** Botão canónico (ModernButton): variantes, tamanhos e estado a carregar. */
import { forwardRef, type ButtonHTMLAttributes, type ReactNode } from 'react';
import { cn } from '@/lib/cn';
import { Spinner } from './feedback';
import { defaultButtonIcon } from './buttonIcons';

/* ───────────────────────── Botões e campos ───────────────────────── */

type Variant = 'primary' | 'outline' | 'ghost' | 'danger' | 'success' | 'secondary' | 'soft' | 'logo';
type Size = 'xs' | 'sm' | 'md' | 'lg';
const VARIANTS: Record<Variant, string> = {
  primary: 'bg-brand-500 text-white shadow-sm hover:bg-brand-600 active:bg-brand-700',
  /** The logo's orange, for the sign-in screen's main action. */
  logo: 'bg-logo-orange text-white shadow-sm hover:brightness-95 active:brightness-90 focus-visible:ring-logo-orange',
  secondary: 'bg-slate-700 text-white shadow-sm hover:bg-slate-800 dark:bg-slate-600 dark:hover:bg-slate-500',
  outline: 'border border-line bg-surface text-fg shadow-sm hover:bg-chrome-fill hover:border-outline',
  ghost: 'text-chrome-soft hover:bg-chrome-fill hover:text-fg',
  soft: 'bg-brand-500/10 text-brand-700 hover:bg-brand-500/15 dark:text-brand-300',
  danger: 'bg-red-500 text-white shadow-sm hover:bg-red-600 active:bg-red-700',
  success: 'bg-emerald-500 text-white shadow-sm hover:bg-emerald-600 active:bg-emerald-700',
};
const SIZES: Record<Size, string> = {
  xs: 'h-7 px-2.5 text-xs gap-1 rounded-md',
  // sm partilha a altura canónica dos campos (FORM_CONTROL_HEIGHT) para alinhar com selects e inputs nas barras.
  sm: 'h-control px-3 text-[13px] gap-1.5 rounded-control',
  md: 'h-control px-4 text-sm gap-2 rounded-control',
  lg: 'h-12 px-6 text-base gap-2 rounded-control',
};

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  /** Sem icon, um texto que começa por uma acção conhecida recebe o ícone dela (buttonIcons.tsx); icon={null} tira-o. */
  variant?: Variant; size?: Size; loading?: boolean; icon?: ReactNode;
  /** Disables the button and says why: tooltip here, a line under the action in the menus. */
  disabledReason?: string | null;
}
export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = 'primary', size = 'md', loading, icon: given, className, children, disabled, disabledReason, type = 'button', title, ...rest }, ref,
) {
  const Auto = given === undefined && typeof children === 'string' ? defaultButtonIcon(children) : null;
  const icon = Auto ? <Auto /> : given;
  const iconOnly = !children && !!icon;
  // Com ícone e texto simples, o texto fica marcado (btn-label): numa barra .btn-collapse o telemóvel mostra só o ícone,
  // e o texto continua para leitores de ecrã e como dica (title).
  const label = !!icon && (typeof children === 'string' || typeof children === 'number');
  // `disabled` means the action does not apply here (no row, other state): the reason would then mislead.
  const reason = disabled ? null : disabledReason;
  return (
    <button ref={ref} type={type} disabled={disabled || loading || !!disabledReason} title={reason ?? title ?? (label ? String(children) : undefined)}
      className={cn('inline-flex shrink-0 select-none items-center justify-center whitespace-nowrap font-medium transition-all duration-150',
        'focus-visible:outline-none focus-visible:ring-4 focus-visible:ring-brand-500/25 disabled:opacity-50',
        // Without pointer events the browser never shows the tooltip that carries the reason.
        reason ? 'cursor-not-allowed' : 'disabled:pointer-events-none',
        VARIANTS[variant], SIZES[size], size === 'xs' && 'btn-xs', iconOnly && 'btn-icon', iconOnly && (size === 'md' || size === 'sm' ? 'w-control px-0' : size === 'xs' ? 'w-7 px-0' : 'w-12 px-0'), className)}
      {...rest}>
      {loading ? <Spinner className="h-4 w-4" /> : icon && <span className="flex shrink-0 items-center [&>svg]:h-[1.1em] [&>svg]:w-[1.1em]">{icon}</span>}
      {label ? <span className="btn-label">{children}</span> : children}
    </button>
  );
});
