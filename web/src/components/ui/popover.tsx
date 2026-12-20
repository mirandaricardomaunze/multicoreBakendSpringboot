/** Menu flutuante partilhado (portal + posição fixa + fecho por Esc/scroll/resize/clique fora) — usado por ActionMenu e Tabs. */
import { useEffect, useState, type CSSProperties, type ReactNode, type RefObject } from 'react';
import { createPortal } from 'react-dom';
import { cn } from '@/lib/cn';

export type MenuPosition = Pick<CSSProperties, 'top' | 'bottom' | 'left' | 'right'>;

/** Estado aberto/fechado de um menu ancorado a um botão; calcula a posição (abre para cima se não houver espaço). */
export function useAnchoredMenu(anchor: RefObject<HTMLElement | null>, { align = 'right', estimatedHeight = 320 }: { align?: 'left' | 'right'; estimatedHeight?: number } = {}) {
  const [pos, setPos] = useState<MenuPosition | null>(null);
  const close = () => setPos(null);
  const toggle = () => {
    if (pos) return close();
    const r = anchor.current?.getBoundingClientRect();
    if (!r) return;
    const below = window.innerHeight - r.bottom;
    const p: MenuPosition = below > Math.min(320, estimatedHeight) || below > r.top ? { top: r.bottom + 4 } : { bottom: window.innerHeight - r.top + 4 };
    if (align === 'right') p.right = Math.max(8, window.innerWidth - r.right); else p.left = Math.max(8, r.left);
    setPos(p);
  };
  useEffect(() => {
    if (!pos) return;
    const key = (e: KeyboardEvent) => { if (e.key === 'Escape') { e.stopPropagation(); close(); } };
    window.addEventListener('keydown', key, true); window.addEventListener('resize', close); window.addEventListener('scroll', close, true);
    return () => { window.removeEventListener('keydown', key, true); window.removeEventListener('resize', close); window.removeEventListener('scroll', close, true); };
  }, [pos]);
  return { open: !!pos, pos, toggle, close };
}

/** Painel do menu (portal no body) com camada para fechar ao clicar fora. */
export function MenuPanel({ pos, onClose, children, className }: { pos: MenuPosition; onClose: () => void; children: ReactNode; className?: string }) {
  return createPortal(
    <>
      <div className="fixed inset-0 z-[70]" onMouseDown={(e) => { e.stopPropagation(); onClose(); }} onClick={(e) => e.stopPropagation()} />
      <div role="menu" style={pos} onClick={(e) => e.stopPropagation()}
        className={cn('fixed z-[71] max-h-[60vh] min-w-[220px] max-w-[320px] animate-pop overflow-y-auto rounded-xl border border-hairline bg-surface p-1 shadow-lift', className)}>
        {children}
      </div>
    </>,
    document.body,
  );
}

/** Item de menu canónico (ícone + texto + tom). */
export function MenuItem({ icon, children, onClick, disabled, tone, iconColor, trailing }: {
  icon?: ReactNode; children: ReactNode; onClick: (e: React.MouseEvent) => void; disabled?: boolean; tone?: 'danger' | 'success'; iconColor?: string; trailing?: ReactNode;
}) {
  return (
    <button type="button" role="menuitem" disabled={disabled} onClick={onClick}
      className={cn('flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-left text-sm transition-colors disabled:cursor-not-allowed disabled:opacity-40',
        tone === 'danger' ? 'text-red-600 hover:bg-red-500/10 dark:text-red-400' : tone === 'success' ? 'text-emerald-700 hover:bg-emerald-500/10 dark:text-emerald-400' : 'text-fg hover:bg-chrome-fill')}>
      <span className={cn('flex w-4 shrink-0 justify-center [&>svg]:h-4 [&>svg]:w-4', !tone && !iconColor && 'text-muted')} style={iconColor ? { color: iconColor } : undefined}>{icon}</span>
      <span className="flex-1 truncate">{children}</span>
      {trailing}
    </button>
  );
}
