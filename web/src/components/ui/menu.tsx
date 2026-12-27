/** Menu "Acções" e barra de selecção — acções sobre a linha seleccionada. */
import { Children, cloneElement, Fragment, isValidElement, useRef, type ReactElement, type ReactNode } from 'react';
import { HiChevronDown, HiEllipsisVertical } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { MenuItem, MenuPanel, useAnchoredMenu } from './popover';
import { Button } from './button';
import { Spinner } from './feedback';

/* ───────────────────────── Menu de acções ───────────────────────── */

export type BtnLike = { onClick?: (e: unknown) => void; icon?: ReactNode; children?: ReactNode; title?: string; 'aria-label'?: string; disabled?: boolean; disabledReason?: string | null; loading?: boolean; variant?: string };
/** The action cannot run now, whatever the cause (state, permission or request in progress). */
export const isBlocked = (p: BtnLike) => !!(p.disabled || p.disabledReason || p.loading);

/** Achata fragmentos, condicionais e um <div> envolvente numa lista de elementos. */
export function flattenActions(node: ReactNode): ReactElement[] {
  const out: ReactElement[] = [];
  Children.forEach(node, (ch) => {
    if (!isValidElement(ch)) return;
    const kids = (ch.props as { children?: ReactNode }).children;
    if (ch.type === 'span' && (kids === undefined || kids === null)) out.push(<hr key={out.length} />); // separador visual
    else if (ch.type === 'span' && typeof kids === 'string') out.push(<h6 key={out.length}>{kids.replace(/:\s*$/, '')}</h6>); // subtítulo
    else if (ch.type === Fragment || ch.type === 'div' || ch.type === 'span') out.push(...flattenActions(kids));
    else out.push(ch);
  });
  return out;
}
export const isButtonLike = (el: ReactElement) => { const p = el.props as BtnLike; return typeof p.onClick === 'function' || p.icon !== undefined; };
const DANGER = /anular|eliminar|apagar|remover|rejeitar|cancelar|desactivar|estornar|abater/i;
export const textOf = (n: ReactNode): string => (typeof n === 'string' || typeof n === 'number' ? String(n) : Array.isArray(n) ? n.map(textOf).join('') : isValidElement(n) ? textOf((n.props as { children?: ReactNode }).children) : '');

/** A menu action declared as data (`items` of RowMenu) instead of as a <Button>. */
export type MenuAction = { label: string; icon?: ReactNode; onClick: () => void; danger?: boolean; hidden?: boolean; disabledReason?: string | null };
export const menuActionButtons = (items: MenuAction[]) => items.filter((i) => !i.hidden).map((i) => (
  <Button key={i.label} icon={i.icon} variant={i.danger ? 'danger' : 'outline'} disabledReason={i.disabledReason} onClick={i.onClick}>{i.label}</Button>
));

/**
 * Acções de uma linha como lista de botões, para o menu "Acções" da tabela: desembrulha menus (⋯, RowMenu com
 * `items`) e grupos. Devolve null quando a célula tem outra coisa além de botões (interruptor, campo…): essa coluna
 * fica na tabela.
 */
export function rowActionItems(node: ReactNode): ReactElement[] | null {
  const out: ReactElement[] = [];
  for (const el of flattenActions(node)) {
    const p = el.props as BtnLike & { items?: MenuAction[] };
    if (el.type === 'hr' || el.type === 'h6') out.push(el);
    else if (el.type === ActionMenu) { const inner = rowActionItems(p.children); if (!inner) return null; out.push(...inner); }
    else if (Array.isArray(p.items) && p.items.every((i) => typeof i?.onClick === 'function'))
      out.push(...menuActionButtons(p.items));
    else if (isButtonLike(el)) out.push(el);
    else return null;
  }
  return out;
}

/**
 * Agrupa botões num único "Acções ▾" (ou "⋯" compacto) para não espalhar a tabela — como o menu de contexto
 * da DocumentTable no desktop. Os filhos são os mesmos <Button> de sempre: o menu reaproveita ícone, texto, disabled e onClick.
 */
export function ActionMenu({ children, label = 'Acções', compact, disabled, align = 'right', header, title }: {
  children: ReactNode; label?: string; compact?: boolean; disabled?: boolean; align?: 'left' | 'right';
  /** Linha informativa no topo do menu (ex.: "Seleccionada: FT 2024/15"). */ header?: ReactNode; title?: string;
}) {
  const trigger = useRef<HTMLButtonElement>(null);
  const items = flattenActions(children);
  // An action blocked with a reason still opens the menu: that is where the reason is read.
  const anyUseful = items.some((el) => { const p = el.props as BtnLike; return !isBlocked(p) || (!!p.disabledReason && !p.disabled); });
  const menu = useAnchoredMenu(trigger, { align, estimatedHeight: items.length * 40 + 16 });

  if (items.length === 0) return null;
  return (
    <>
      <Button ref={trigger} size={compact ? 'xs' : 'md'} variant={compact ? 'ghost' : 'outline'} disabled={disabled || !anyUseful}
        onClick={(e) => { e.stopPropagation(); menu.toggle(); }}
        aria-haspopup="menu" aria-expanded={menu.open} title={title ?? label}
        icon={compact ? <HiEllipsisVertical className="!h-5 !w-5" /> : undefined} className={cn(menu.open && 'bg-chrome-fill')}>
        {!compact && <>{label}<HiChevronDown className={cn('h-3.5 w-3.5 transition-transform', menu.open && 'rotate-180')} /></>}
      </Button>
      {menu.pos && (
        <MenuPanel pos={menu.pos} onClose={menu.close}>
          {header && <div className="mb-1 border-b border-hairline px-3 pb-2 pt-1.5 text-xs text-muted">{header}</div>}
          {items.map((el, k) => {
            if (el.type === 'hr') return k > 0 && k < items.length - 1 ? <div key={k} className="my-1 border-t border-hairline" /> : null;
            if (el.type === 'h6') return <div key={k} className="px-3 pb-1 pt-2 text-[10px] font-bold uppercase tracking-wider text-muted">{(el.props as { children?: ReactNode }).children}</div>;
            if (!isButtonLike(el)) return <div key={k} className="px-2 py-1">{el}</div>;
            const p = el.props as BtnLike;
            const text = textOf(p.children) || p.title || p['aria-label'] || 'Acção';
            const tone = p.variant === 'danger' || DANGER.test(text) ? 'danger' : p.variant === 'success' ? 'success' : undefined;
            return (
              <MenuItem key={k} tone={tone} disabled={isBlocked(p)} disabledReason={p.disabled ? null : p.disabledReason} icon={p.loading ? <Spinner className="h-4 w-4" /> : p.icon}
                onClick={(e) => { menu.close(); p.onClick?.(e); }}>{text}</MenuItem>
            );
          })}
        </MenuPanel>
      )}
    </>
  );
}

/**
 * Faixa compacta "Seleccionada: Nº…  [Acção principal] [Acções ▾]" para as acções que actuam sobre a linha escolhida
 * na tabela (WEB_UI_CONSISTENCY_SPEC §4, UI-09). `primary` is the row's main action (Faturar, Liquidar, Aprovar): shown
 * as a button beside the menu while it applies to the selected row, and inside the menu (disabled) otherwise.
 */
export function SelectionBar({ label, children, extra, inline, primary }: { label: ReactNode; children: ReactNode; extra?: ReactNode; inline?: boolean; primary?: ReactElement }) {
  const { disabled, disabledReason } = (primary?.props ?? {}) as BtnLike;
  const shown = !!primary && !disabled && !disabledReason;
  const visible = shown ? cloneElement(primary as ReactElement<BtnLike & { size?: string }>, { size: 'md' }) : null;
  const items = <>{children}{primary && !shown && primary}</>;
  // Inline, a thin divider keeps the row's actions apart from the page's buttons (Actualizar, Novo…) beside them.
  if (inline) return <>{extra}<span aria-hidden className="mx-0.5 hidden h-6 w-px self-center bg-hairline sm:block" />{visible}<ActionMenu header={label} title={typeof label === 'string' ? label : undefined}>{items}</ActionMenu></>;
  return (
    <div className="my-3 flex min-h-[44px] flex-wrap items-center gap-2 rounded-lg border border-hairline bg-thead/60 px-3 py-1.5">
      <span className="min-w-0 flex-1 truncate text-xs text-muted">{label}</span>
      {extra}
      {visible}
      <ActionMenu label="Acções">{items}</ActionMenu>
    </div>
  );
}
