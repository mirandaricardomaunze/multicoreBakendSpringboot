/** Abas (styleTabbedPaneMulticore) com excesso no menu "Mais", e estado da aba no URL. */
import { useEffect, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { HiChevronDown } from 'react-icons/hi2';
import { cn } from '@/lib/cn';
import { MenuItem, MenuPanel, useAnchoredMenu } from './popover';
import { useCurrentModule } from './tokens';

export interface TabItem { id: string; label: ReactNode; icon?: ReactNode; count?: number }
/**
 * Abas com linha de acento (styleTabbedPaneMulticore) e ícones coloridos. As abas que não cabem na linha passam
 * para o botão "Mais ▾" no fim; a aba activa fica sempre visível (troca com a última que cabe).
 */
export function Tabs({ tabs, active, onChange, className }: { tabs: TabItem[]; active: string; onChange: (id: string) => void; className?: string }) {
  const bar = useRef<HTMLDivElement>(null);
  const measure = useRef<HTMLDivElement>(null);
  const moreBtn = useRef<HTMLButtonElement>(null);
  const mod = useCurrentModule();
  const color = mod?.color ?? '#8b5cf6';
  const [fit, setFit] = useState(tabs.length);
  const tabsKey = tabs.map((t) => `${t.id}:${t.count ?? ''}`).join('|');
  const menu = useAnchoredMenu(moreBtn, { estimatedHeight: tabs.length * 40 });

  // Mede as larguras reais (cópia invisível) e calcula quantas abas cabem; repete quando a largura muda.
  useLayoutEffect(() => {
    const calc = () => {
      const avail = bar.current?.clientWidth ?? 0;
      const kids = Array.from(measure.current?.children ?? []) as HTMLElement[];
      if (!avail || kids.length === 0) return;
      const gap = 4;
      const widths = kids.slice(0, tabs.length).map((k) => k.offsetWidth);
      const moreW = kids[tabs.length]?.offsetWidth ?? 90;
      const total = widths.reduce((a, b) => a + b + gap, -gap);
      if (total <= avail) { setFit(tabs.length); return; }
      let used = moreW; let n = 0;
      for (const w of widths) { if (used + w + gap > avail) break; used += w + gap; n++; }
      setFit(Math.max(1, n));
    };
    calc();
    const ro = new ResizeObserver(calc);
    if (bar.current) ro.observe(bar.current);
    return () => ro.disconnect();
  }, [tabsKey]); // eslint-disable-line react-hooks/exhaustive-deps

  const activeIdx = tabs.findIndex((t) => t.id === active);
  let shown = tabs.slice(0, fit);
  if (fit < tabs.length && activeIdx >= fit) shown = [...tabs.slice(0, fit - 1), tabs[activeIdx]];
  const hidden = tabs.filter((t) => !shown.includes(t));

  const tabBtn = (t: TabItem, interactive = true) => {
    const on = active === t.id;
    return (
      <button key={t.id} type="button" role={interactive ? 'tab' : undefined} aria-selected={interactive ? on : undefined} tabIndex={interactive ? undefined : -1}
        onClick={interactive ? () => onChange(t.id) : undefined}
        className={cn('group relative flex shrink-0 items-center gap-2 whitespace-nowrap rounded-t-lg px-3.5 pb-2.5 pt-2 text-sm font-medium transition-colors',
          on ? 'bg-surface/60 text-fg' : 'text-muted hover:bg-chrome-fill/60 hover:text-fg')}>
        {t.icon && <span className="flex [&>svg]:h-4 [&>svg]:w-4" style={{ color }}>{t.icon}</span>}
        {t.label}
        {t.count !== undefined && <span className={cn('rounded-full px-1.5 text-[11px] font-semibold tabular', on ? 'bg-accent/15 text-accent' : 'bg-chrome-fill text-muted')}>{t.count}</span>}
        <span className={cn('absolute inset-x-2 -bottom-px h-[3px] rounded-full transition-all', on ? 'bg-accent' : 'bg-transparent')} />
      </button>
    );
  };
  const moreLabel = (n: number) => <>Mais <span className="rounded-full bg-chrome-fill px-1.5 text-[11px] font-semibold tabular text-muted">{n}</span><HiChevronDown className="h-3.5 w-3.5" /></>;

  return (
    <div className={cn('relative mb-5', className)}>
      {/* cópia invisível só para medir */}
      <div ref={measure} aria-hidden className="pointer-events-none invisible absolute left-0 top-0 flex gap-1" style={{ height: 0, overflow: 'hidden' }}>
        {tabs.map((t) => tabBtn(t, false))}
        <button type="button" tabIndex={-1} className="flex shrink-0 items-center gap-1.5 whitespace-nowrap px-3.5 pb-2.5 pt-2 text-sm font-medium">{moreLabel(tabs.length)}</button>
      </div>
      <div ref={bar} role="tablist" className="flex gap-1 border-b border-hairline">
        {shown.map((t) => tabBtn(t))}
        {hidden.length > 0 && (
          <button ref={moreBtn} type="button" onClick={menu.toggle} aria-haspopup="menu" aria-expanded={menu.open} title="Outras abas"
            className={cn('relative flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-t-lg px-3.5 pb-2.5 pt-2 text-sm font-medium text-muted transition-colors hover:bg-chrome-fill/60 hover:text-fg',
              menu.open && 'bg-chrome-fill/60 text-fg')}>
            {moreLabel(hidden.length)}
          </button>
        )}
      </div>
      {menu.pos && (
        <MenuPanel pos={menu.pos} onClose={menu.close}>
          {hidden.map((t) => (
            <MenuItem key={t.id} icon={t.icon} iconColor={color} onClick={() => { menu.close(); onChange(t.id); }}
              trailing={t.count !== undefined ? <span className="rounded-full bg-chrome-fill px-1.5 text-[11px] font-semibold tabular text-muted">{t.count}</span> : undefined}>
              {t.label}
            </MenuItem>
          ))}
        </MenuPanel>
      )}
    </div>
  );
}

/** Estado de separador guardado no URL (?tab=) para que recarregar mantenha o ecrã. */
export function useTab(defaultTab: string): [string, (t: string) => void] {
  const location = useLocation();
  const fromUrl = () => new URLSearchParams(window.location.search).get('tab') ?? defaultTab;
  const [tab, setTab] = useState(fromUrl);
  useEffect(() => { setTab(fromUrl()); }, [location.search]); // eslint-disable-line react-hooks/exhaustive-deps
  const change = (t: string) => {
    setTab(t);
    const url = new URL(window.location.href);
    url.searchParams.set('tab', t);
    window.history.replaceState(window.history.state, '', url);
  };
  return [tab, change];
}
