/**
 * Moldura da aplicação — MainFrame do desktop: CollapsibleSidebar (224 px / ícones), TopNavBar com breadcrumb,
 * pesquisa global (Ctrl+K), selector de empresa, tema e densidade, e StatusBar no rodapé (MULTICORE_UI_POLISH_SPEC §2).
 * Em ecrãs estreitos a barra lateral é uma gaveta.
 */
import { Suspense, useEffect, useMemo, useState, type ReactNode } from 'react';
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import {
  HiOutlineArrowRightOnRectangle, HiOutlineBars3, HiOutlineChevronDoubleLeft, HiOutlineChevronDoubleRight, HiOutlineMagnifyingGlass,
  HiOutlineBuildingOffice2, HiOutlineStar, HiStar, HiOutlineBell, HiOutlineQuestionMarkCircle, HiChevronRight, HiOutlineUserCircle,
  HiOutlineAdjustmentsHorizontal, HiOutlineClock, HiOutlineXMark, HiChevronUpDown, HiCheck, HiOutlineSun, HiOutlineMoon, HiOutlineEye,
} from 'react-icons/hi2';
import { useActiveCompany, useActiveRole, useSession } from '@/auth/session';
import { logout } from '@/auth/authApi';
import { onOperationWarning } from '@/api/http';
import { Kbd, Loading, Logo, toastWarning } from '@/components/ui';
import { ROLE_LABELS } from '@/lib/labels';
import { cn } from '@/lib/cn';
import { MODULES, moduleEnabled } from './modules';
import { useMenuModules } from './useMenuModules';
import { DENSITY_LABELS, THEME_LABELS, useUiPrefs } from './theme';
import { CommandPalette, COMMAND_ICONS, type CommandItem } from './CommandPalette';

export { useCapabilities } from './useMenuModules';

const initials = (s?: string | null) => (s ?? '?').split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('');

export default function AppLayout() {
  const session = useSession();
  const company = useActiveCompany();
  const location = useLocation();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const prefs = useUiPrefs();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const collapsed = prefs.sidebarCollapsed;

  useEffect(() => { onOperationWarning((m) => toastWarning(m, 7000)); return () => onOperationWarning(null); }, []);
  useEffect(() => setMobileOpen(false), [location.pathname]);

  const { sections, allowed, caps, hidden } = useMenuModules();
  const favorites = prefs.favorites.filter((c) => allowed.has(c));

  const card = location.pathname.split('/')[1] || 'dashboard';
  const tabParam = new URLSearchParams(location.search).get('tab');
  const activeCard = card === 'comercial' && tabParam === 'movimentos' && allowed.has('movimentos') ? 'movimentos' : card;
  const current = MODULES[activeCard];
  const section = sections.find((s) => s.cards.includes(activeCard))?.title;

  useEffect(() => { document.title = `${current?.title ?? 'Multicore'} · ${company?.name ?? 'Multicore ERP'}`; }, [current, company]);

  // Se o perfil da empresa desliga o módulo aberto, volta ao painel (SectorModules.attachToFrame).
  useEffect(() => {
    if (current && !moduleEnabled(activeCard, caps, hidden)) {
      toast(`«${current.title}» não está activo nesta empresa. Voltou ao Painel Inicial.`);
      navigate('/dashboard', { replace: true });
    }
  }, [caps, hidden, activeCard, current, navigate]);

  const switchCompany = (id: number) => {
    session.selectCompany(id);
    qc.clear();
    navigate(session.superAdmin ? '/plataforma' : '/dashboard');
    toast.success(`Empresa activa: ${session.companies.find((c) => c.id === id)?.name}`);
  };
  const doLogout = async () => { await logout(); qc.clear(); session.signOut(); };

  // Atalhos globais: Ctrl+K pesquisa, Ctrl+B menu, F11 ecrã completo (PESQUISA_GLOBAL_ATALHOS_SPEC §3)
  useEffect(() => {
    const h = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); setPaletteOpen((o) => !o); }
      else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'b' && card !== 'pos') { e.preventDefault(); prefs.toggleSidebar(); }
    };
    window.addEventListener('keydown', h);
    return () => window.removeEventListener('keydown', h);
  }, [card, prefs]);

  const commands: CommandItem[] = useMemo(() => [
    ...sections.flatMap((s) => s.cards.map((c) => {
      const m = MODULES[c];
      return { id: `nav_${c}`, title: m.title, category: s.title, icon: m.icon, color: m.color, keywords: m.keywords, run: () => navigate(`/${c}${m.search ?? ''}`) };
    })),
    ...session.companies.filter((c) => c.id !== session.activeCompanyId).map((c) => ({
      id: `co_${c.id}`, title: `Mudar para ${c.name}`, category: 'Empresas', icon: <HiOutlineBuildingOffice2 />, color: '#64748b', keywords: 'empresa trocar', run: () => switchCompany(c.id!),
    })),
    { id: 'act_theme', title: `Tema: ${THEME_LABELS[prefs.theme]} → mudar`, category: 'Ferramentas', icon: COMMAND_ICONS.theme, color: '#f59e0b', keywords: 'tema escuro claro alto contraste', run: prefs.cycleTheme },
    { id: 'act_density', title: `Densidade: ${DENSITY_LABELS[prefs.density]} → mudar`, category: 'Ferramentas', icon: <HiOutlineAdjustmentsHorizontal />, color: '#3b82f6', keywords: 'densidade compacto confortavel zoom', run: prefs.cycleDensity },
    { id: 'act_sidebar', title: 'Alternar menu lateral', category: 'Ferramentas', icon: COMMAND_ICONS.sidebar, color: '#64748b', shortcut: 'Ctrl+B', run: prefs.toggleSidebar },
    { id: 'act_full', title: 'Ecrã completo', category: 'Ferramentas', icon: COMMAND_ICONS.fullscreen, color: '#64748b', shortcut: 'F11', run: () => (document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen()) },
    { id: 'act_logout', title: 'Terminar sessão', category: 'Sistema', icon: COMMAND_ICONS.logout, color: '#ef4444', keywords: 'sair logout', run: doLogout },
  ], [sections, session.companies, session.activeCompanyId, prefs.theme, prefs.density]); // eslint-disable-line react-hooks/exhaustive-deps

  const navItem = (c: string, inFavs = false, compact = collapsed) => {
    const m = MODULES[c];
    const on = activeCard === c;
    const fav = prefs.favorites.includes(c);
    return (
      <div key={`${inFavs ? 'f' : 'n'}-${c}`} className="group/item relative">
        <Link to={`/${c}${m.search ?? ''}`} title={compact ? m.title : undefined}
          className={cn('relative flex h-9 items-center gap-3 rounded-lg px-2.5 text-[13px] font-medium transition-colors',
            on ? 'text-fg' : 'text-chrome-soft hover:bg-chrome-fill hover:text-fg', compact && 'justify-center px-0')}
          style={on ? { background: `${m.color}17` } : undefined}>
          {on && <span className="absolute inset-y-1.5 left-0 w-[3px] rounded-r-full" style={{ background: m.color }} />}
          <span className="flex shrink-0" style={{ color: m.color }}>{m.icon}</span>
          {!compact && <span className="truncate pr-5">{m.title}</span>}
        </Link>
        {!compact && (
          <button type="button" onClick={() => prefs.toggleFavorite(c)} aria-label={fav ? 'Remover dos favoritos' : 'Adicionar aos favoritos'}
            className={cn('absolute right-1.5 top-1/2 -translate-y-1/2 rounded p-0.5 text-amber-500 transition-opacity', fav && !inFavs ? 'opacity-70' : 'opacity-0 group-hover/item:opacity-100')}>
            {fav ? <HiStar className="h-3.5 w-3.5" /> : <HiOutlineStar className="h-3.5 w-3.5 text-muted" />}
          </button>
        )}
      </div>
    );
  };

  const sidebar = (compact: boolean) => (
    <aside className={cn('relative flex h-full flex-col border-r border-chrome-border bg-chrome transition-[width] duration-200', compact ? 'w-16' : 'w-sidebar')}>
      <div className={cn('flex h-14 shrink-0 items-center gap-2.5 border-b border-chrome-border', compact ? 'justify-center' : 'px-4')}>
        <Logo size={32} />
        {!compact && (
          <div className="min-w-0 leading-tight">
            <div className="text-[13px] font-extrabold tracking-[0.14em] text-fg">MULTICORE</div>
            <div className="truncate text-[11px] text-muted">{company?.name ?? 'ERP Profissional'}</div>
          </div>
        )}
      </div>
      {/* Recolher/expandir: botão redondo a flutuar na aresta do menu, à altura do cabeçalho (só em ecrã largo). */}
      <button type="button" onClick={prefs.toggleSidebar} title={compact ? 'Expandir menu (Ctrl+B)' : 'Recolher menu (Ctrl+B)'}
        aria-label={compact ? 'Expandir menu' : 'Recolher menu'}
        className="absolute -right-3 top-[1.125rem] z-30 hidden h-6 w-6 items-center justify-center rounded-full border border-chrome-border bg-surface text-muted shadow-md transition hover:scale-110 hover:border-brand-500 hover:text-brand-600 focus:outline-none focus-visible:ring-2 focus-visible:ring-brand-500/40 lg:flex">
        {compact ? <HiOutlineChevronDoubleRight className="h-3.5 w-3.5" /> : <HiOutlineChevronDoubleLeft className="h-3.5 w-3.5" />}
      </button>
      <nav className="flex-1 space-y-4 overflow-y-auto overflow-x-hidden px-2 py-3">
        {favorites.length > 0 && (
          <div>
            {!compact ? <div className="flex items-center gap-1 px-2.5 pb-1 text-[10px] font-bold uppercase tracking-wider text-amber-600 dark:text-amber-400"><HiStar /> Favoritos</div> : <div className="mx-3 mb-1 border-t border-chrome-border" />}
            <div className="space-y-0.5">{favorites.map((c) => navItem(c, true, compact))}</div>
          </div>
        )}
        {sections.map((s) => (
          <div key={s.title}>
            {!compact ? <div className="px-2.5 pb-1 text-[10px] font-bold uppercase tracking-wider text-muted">{s.title}</div> : <div className="mx-3 mb-1 border-t border-chrome-border" />}
            <div className="space-y-0.5">{s.cards.map((c) => navItem(c, false, compact))}</div>
          </div>
        ))}
      </nav>
    </aside>
  );

  return (
    <div className="flex h-dvh overflow-hidden bg-app">
      <div className="relative z-20 hidden lg:block">{sidebar(collapsed)}</div>
      {mobileOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div className="absolute inset-0 animate-fade-in bg-slate-950/50" onClick={() => setMobileOpen(false)} />
          <div className="relative h-full w-[min(84vw,288px)] animate-slide-in-left shadow-modal [&>aside]:w-full">
            {sidebar(false)}
            <button type="button" onClick={() => setMobileOpen(false)} className="absolute right-2 top-3 rounded-lg p-1.5 text-muted hover:bg-chrome-fill" aria-label="Fechar menu"><HiOutlineXMark className="h-5 w-5" /></button>
          </div>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex h-14 shrink-0 items-center gap-2 border-b border-chrome-border bg-chrome px-3 sm:gap-3 sm:px-4">
          <button type="button" className="rounded-lg p-2 text-chrome-soft hover:bg-chrome-fill lg:hidden" onClick={() => setMobileOpen(true)} aria-label="Abrir menu"><HiOutlineBars3 className="h-5 w-5" /></button>
          <nav aria-label="Localização" className="flex min-w-0 flex-1 items-center gap-1.5 text-sm">
            {section && <span className="hidden truncate text-muted md:inline">{section}</span>}
            {section && <HiChevronRight className="hidden h-3.5 w-3.5 shrink-0 text-muted md:block" />}
            {current && <span className="flex shrink-0 [&>svg]:h-4 [&>svg]:w-4" style={{ color: current.color }}>{current.icon}</span>}
            <span className="truncate font-semibold text-fg">{current?.title ?? 'Multicore'}</span>
          </nav>

          <button type="button" onClick={() => setPaletteOpen(true)}
            className="hidden h-9 w-64 items-center gap-2 rounded-lg border border-outline/70 bg-app/60 px-3 text-sm text-muted transition hover:border-outline hover:text-fg md:flex">
            <HiOutlineMagnifyingGlass className="h-4 w-4" /> <span className="flex-1 text-left">Pesquisar…</span> <Kbd>Ctrl K</Kbd>
          </button>
          <IconButton label="Pesquisar" onClick={() => setPaletteOpen(true)} className="md:hidden"><HiOutlineMagnifyingGlass /></IconButton>

          {session.companies.length > 1 && <CompanySwitcher onSwitch={switchCompany} />}

          {allowed.has('ajuda') && <IconButton label="Guia rápido" onClick={() => navigate('/ajuda')}><HiOutlineQuestionMarkCircle /></IconButton>}
          {allowed.has('notifications') && <IconButton label="Notificações" onClick={() => navigate('/notifications')}><HiOutlineBell /></IconButton>}
          <IconButton label={`Tema: ${THEME_LABELS[prefs.theme]} (clique para mudar)`} onClick={prefs.cycleTheme}>{THEME_ICONS[prefs.theme]}</IconButton>

          <UserMenu onLogout={doLogout} onProfile={allowed.has('meu-perfil') ? () => navigate('/meu-perfil') : undefined} />
        </header>

        <main className="min-h-0 flex-1 overflow-y-auto">
          <div className="mx-auto w-full max-w-[1680px] p-3 sm:p-4 lg:p-6">
            <Suspense fallback={<Loading />}>
              <Outlet />
            </Suspense>
          </div>
        </main>

        {/* The till needs the height; company, user and session are already at the top of the POS. */}
        {card !== 'pos' && <StatusBar module={current?.title} company={company?.name} user={session.displayName} />}
      </div>

      <CommandPalette open={paletteOpen} onClose={() => setPaletteOpen(false)} items={commands} />
    </div>
  );
}

function IconButton({ children, label, onClick, className }: { children: ReactNode; label: string; onClick: () => void; className?: string }) {
  return (
    <button type="button" onClick={onClick} title={label} aria-label={label}
      className={cn('flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-chrome-soft transition hover:bg-chrome-fill hover:text-fg [&>svg]:h-5 [&>svg]:w-5', className)}>
      {children}
    </button>
  );
}

function CompanySwitcher({ onSwitch }: { onSwitch: (id: number) => void }) {
  const { companies, activeCompanyId } = useSession();
  const [open, setOpen] = useState(false);
  const active = companies.find((c) => c.id === activeCompanyId);
  return (
    <div className="relative">
      <button type="button" onClick={() => setOpen(!open)} title="Mudar de empresa"
        className="flex h-9 max-w-[220px] items-center gap-2 rounded-lg border border-outline/70 px-2.5 text-sm text-fg hover:bg-chrome-fill">
        <HiOutlineBuildingOffice2 className="h-4 w-4 shrink-0 text-brand-500" />
        <span className="hidden truncate sm:inline">{active?.name}</span>
        <HiChevronUpDown className="h-4 w-4 shrink-0 text-muted" />
      </button>
      {open && (
        <>
          <div className="fixed inset-0 z-30" onClick={() => setOpen(false)} />
          <div className="absolute right-0 z-40 mt-1.5 w-72 animate-pop overflow-hidden rounded-xl border border-hairline bg-surface p-1 shadow-lift">
            <div className="px-3 py-1.5 text-[10px] font-bold uppercase tracking-wider text-muted">Empresas</div>
            {companies.map((c) => (
              <button key={c.id} type="button" onClick={() => { setOpen(false); if (c.id !== activeCompanyId) onSwitch(c.id!); }}
                className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-left text-sm hover:bg-chrome-fill">
                <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-brand-500/10 text-xs font-bold text-brand-600">{initials(c.name)}</span>
                <span className="min-w-0 flex-1"><span className="block truncate font-medium text-fg">{c.name}</span><span className="text-xs text-muted">{ROLE_LABELS[c.role ?? ''] ?? c.role}</span></span>
                {c.id === activeCompanyId && <HiCheck className="h-4 w-4 text-brand-500" />}
              </button>
            ))}
          </div>
        </>
      )}
    </div>
  );
}

function UserMenu({ onLogout, onProfile }: { onLogout: () => void; onProfile?: () => void }) {
  const { displayName, username, superAdmin } = useSession();
  const role = useActiveRole();
  const prefs = useUiPrefs();
  const [open, setOpen] = useState(false);
  const roleLabel = superAdmin ? 'Super-administrador' : ROLE_LABELS[role ?? ''] ?? role;
  return (
    <div className="relative">
      <button type="button" onClick={() => setOpen(!open)} className="flex h-9 items-center gap-2 rounded-lg pl-1 pr-1 hover:bg-chrome-fill sm:pr-2" aria-label="Menu do utilizador">
        <span className="flex h-7 w-7 items-center justify-center rounded-full bg-gradient-to-br from-accent to-brand-500 text-[11px] font-bold text-white">{initials(displayName)}</span>
        <span className="hidden text-left leading-tight xl:block"><span className="block max-w-[140px] truncate text-[13px] font-semibold text-fg">{displayName}</span><span className="block text-[11px] text-muted">{roleLabel}</span></span>
      </button>
      {open && (
        <>
          <div className="fixed inset-0 z-30" onClick={() => setOpen(false)} />
          <div className="absolute right-0 z-40 mt-1.5 w-64 animate-pop overflow-hidden rounded-xl border border-hairline bg-surface shadow-lift">
            <div className="border-b border-hairline px-4 py-3"><div className="truncate text-sm font-semibold text-fg">{displayName}</div><div className="truncate text-xs text-muted">{username} · {roleLabel}</div></div>
            <div className="p-1">
              {onProfile && <MenuRow icon={<HiOutlineUserCircle />} onClick={() => { setOpen(false); onProfile(); }}>Os meus recibos e férias</MenuRow>}
              <CycleRow icon={THEME_ICONS[prefs.theme]} label="Tema" value={THEME_LABELS[prefs.theme]} onClick={prefs.cycleTheme} />
              <CycleRow icon={<HiOutlineAdjustmentsHorizontal />} label="Densidade" value={DENSITY_LABELS[prefs.density]} onClick={prefs.cycleDensity} />
            </div>
            <div className="border-t border-hairline p-1">
              <MenuRow icon={<HiOutlineArrowRightOnRectangle />} onClick={onLogout} danger>Terminar sessão</MenuRow>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
function MenuRow({ icon, children, onClick, danger }: { icon: ReactNode; children: ReactNode; onClick: () => void; danger?: boolean }) {
  return (
    <button type="button" onClick={onClick} className={cn('flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm [&>svg]:h-4 [&>svg]:w-4', danger ? 'text-red-600 hover:bg-red-500/10' : 'text-fg hover:bg-chrome-fill')}>
      {icon}{children}
    </button>
  );
}
const THEME_ICONS: Record<keyof typeof THEME_LABELS, ReactNode> = { light: <HiOutlineSun />, dark: <HiOutlineMoon />, contrast: <HiOutlineEye /> };

/** Linha do menu que passa ao valor seguinte a cada clique (tema, densidade); o menu fica aberto para ver o efeito. */
function CycleRow({ icon, label, value, onClick }: { icon: ReactNode; label: string; value: string; onClick: () => void }) {
  return (
    <button type="button" onClick={onClick} title={`${label}: ${value} (clique para mudar)`}
      className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-fg hover:bg-chrome-fill [&>svg]:h-4 [&>svg]:w-4">
      {icon}<span>{label}</span>
      <span className="ml-auto rounded-md bg-chrome-fill px-2 py-0.5 text-xs font-medium text-muted">{value}</span>
    </button>
  );
}

/** StatusBar (24 px): módulo activo · empresa · utilizador · hora (actualiza a cada 60 s). */
function StatusBar({ module, company, user }: { module?: string; company?: string | null; user?: string | null }) {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => { const t = setInterval(() => setNow(new Date()), 60_000); return () => clearInterval(t); }, []);
  return (
    <footer className="hidden h-6 shrink-0 items-center gap-3 border-t border-chrome-border bg-thead px-4 text-[11px] text-muted md:flex">
      <span className="truncate">{module}</span>
      <span className="ml-auto flex items-center gap-1 truncate"><HiOutlineBuildingOffice2 className="h-3 w-3" />{company ?? '—'}</span>
      <span className="text-hairline">|</span>
      <span className="flex items-center gap-1 truncate"><HiOutlineUserCircle className="h-3 w-3" />{user}</span>
      <span className="text-hairline">|</span>
      <span className="flex items-center gap-1 tabular"><HiOutlineClock className="h-3 w-3" />{now.toLocaleTimeString('pt-PT', { hour: '2-digit', minute: '2-digit' })}</span>
    </footer>
  );
}
