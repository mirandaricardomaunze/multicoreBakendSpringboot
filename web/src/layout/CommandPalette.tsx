/**
 * Pesquisa global (Ctrl+K) — GlobalSearchDialog do desktop (PESQUISA_GLOBAL_ATALHOS_SPEC §2):
 * correspondência sem maiúsculas no título, categoria e sinónimos; ↑/↓ move, Enter executa, Esc fecha.
 */
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { HiOutlineMagnifyingGlass, HiOutlineSun, HiOutlineArrowsPointingOut, HiOutlineArrowRightOnRectangle, HiOutlineBars3BottomLeft } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { Kbd } from '@/components/ui';

export interface CommandItem {
  id: string;
  title: string;
  category: string;
  icon: ReactNode;
  color: string;
  keywords?: string;
  shortcut?: string;
  run: () => void;
}

const norm = (s: string) => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();

export function CommandPalette({ open, onClose, items }: { open: boolean; onClose: () => void; items: CommandItem[] }) {
  const [q, setQ] = useState('');
  const [sel, setSel] = useState(0);
  const listRef = useRef<HTMLDivElement>(null);
  useEffect(() => { if (open) { setQ(''); setSel(0); } }, [open]);

  const results = useMemo(() => {
    const t = norm(q.trim());
    if (!t) return items;
    return items.filter((i) => norm(`${i.title} ${i.category} ${i.keywords ?? ''}`).includes(t));
  }, [q, items]);
  useEffect(() => setSel(0), [q]);
  useEffect(() => { listRef.current?.querySelector(`[data-idx="${sel}"]`)?.scrollIntoView({ block: 'nearest' }); }, [sel]);

  if (!open) return null;
  const run = (i?: CommandItem) => { if (!i) return; onClose(); i.run(); };
  const groups = results.reduce<Record<string, Array<CommandItem & { idx: number }>>>((acc, it, idx) => {
    (acc[it.category] ??= []).push({ ...it, idx });
    return acc;
  }, {});

  return createPortal(
    <div className="fixed inset-0 z-[60] flex animate-fade-in items-start justify-center bg-slate-950/50 p-3 pt-[10vh] backdrop-blur-[2px]" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="w-full max-w-xl animate-pop overflow-hidden rounded-2xl border border-hairline bg-surface shadow-modal">
        <div className="flex items-center gap-3 border-b border-hairline px-4">
          <HiOutlineMagnifyingGlass className="h-5 w-5 shrink-0 text-muted" />
          <input autoFocus value={q} onChange={(e) => setQ(e.target.value)} placeholder="Ir para módulo ou acção…"
            className="h-14 w-full bg-transparent text-base text-fg outline-none placeholder:text-muted"
            onKeyDown={(e) => {
              if (e.key === 'ArrowDown') { e.preventDefault(); setSel((s) => Math.min(s + 1, results.length - 1)); }
              if (e.key === 'ArrowUp') { e.preventDefault(); setSel((s) => Math.max(s - 1, 0)); }
              if (e.key === 'Enter') { e.preventDefault(); run(results[sel]); }
              if (e.key === 'Escape') { e.preventDefault(); onClose(); }
            }} />
          <Kbd>Esc</Kbd>
        </div>
        <div ref={listRef} className="max-h-[60vh] overflow-y-auto p-2">
          {results.length === 0 && <div className="py-10 text-center text-sm text-muted">Nenhum resultado para «{q}».</div>}
          {Object.entries(groups).map(([cat, list]) => (
            <div key={cat} className="mb-1">
              <div className="px-3 pb-1 pt-2 text-[10px] font-bold uppercase tracking-wider text-muted">{cat}</div>
              {list.map((it) => (
                <button key={it.id} type="button" data-idx={it.idx} onMouseEnter={() => setSel(it.idx)} onClick={() => run(it)}
                  className={cn('flex w-full items-center gap-3 rounded-lg px-3 py-2 text-left text-sm', sel === it.idx ? 'bg-brand-500/10 text-fg' : 'text-fg/90')}>
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg [&>svg]:h-4 [&>svg]:w-4" style={{ background: `${it.color}1a`, color: it.color }}>{it.icon}</span>
                  <span className="flex-1 truncate font-medium">{it.title}</span>
                  {it.shortcut && <Kbd>{it.shortcut}</Kbd>}
                </button>
              ))}
            </div>
          ))}
        </div>
        <div className="hidden items-center gap-4 border-t border-hairline bg-thead/50 px-4 py-2 text-[11px] text-muted sm:flex">
          <span className="flex items-center gap-1"><Kbd>↑</Kbd><Kbd>↓</Kbd> navegar</span>
          <span className="flex items-center gap-1"><Kbd>Enter</Kbd> abrir</span>
          <span className="flex items-center gap-1"><Kbd>Ctrl</Kbd><Kbd>K</Kbd> pesquisa</span>
        </div>
      </div>
    </div>,
    document.body,
  );
}

export const COMMAND_ICONS = {
  theme: <HiOutlineSun />, fullscreen: <HiOutlineArrowsPointingOut />, logout: <HiOutlineArrowRightOnRectangle />, sidebar: <HiOutlineBars3BottomLeft />,
};
