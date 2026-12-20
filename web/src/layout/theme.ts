/**
 * Preferências de interface — equivalentes a UIHelper.cycleTheme(), UiDensityManager e SidebarFavoritesManager do desktop.
 * Guardadas por browser (localStorage), aplicadas como classes no <html> antes do primeiro ecrã.
 */
import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export type ThemeMode = 'light' | 'dark' | 'contrast';
export type Density = 'compact' | 'standard' | 'comfortable';

export const THEME_LABELS: Record<ThemeMode, string> = { light: 'Claro', dark: 'Escuro', contrast: 'Alto contraste' };
export const DENSITY_LABELS: Record<Density, string> = { compact: 'Compacto', standard: 'Padrão', comfortable: 'Confortável' };

interface UiPrefs {
  theme: ThemeMode;
  density: Density;
  sidebarCollapsed: boolean;
  favorites: string[];
  setTheme: (t: ThemeMode) => void;
  cycleTheme: () => void;
  setDensity: (d: Density) => void;
  cycleDensity: () => void;
  toggleSidebar: () => void;
  toggleFavorite: (card: string) => void;
}

export function applyUiPrefs(theme: ThemeMode, density: Density) {
  const el = document.documentElement;
  el.classList.toggle('dark', theme !== 'light');
  el.classList.toggle('contrast', theme === 'contrast');
  el.classList.toggle('density-compact', density === 'compact');
  el.classList.toggle('density-comfortable', density === 'comfortable');
}

const THEMES: ThemeMode[] = ['light', 'dark', 'contrast'];
const DENSITIES: Density[] = ['compact', 'standard', 'comfortable'];

export const useUiPrefs = create<UiPrefs>()(
  persist(
    (set, get) => ({
      theme: 'light',
      density: 'standard',
      sidebarCollapsed: false,
      favorites: [],
      setTheme: (theme) => { applyUiPrefs(theme, get().density); set({ theme }); },
      cycleTheme: () => get().setTheme(THEMES[(THEMES.indexOf(get().theme) + 1) % THEMES.length]),
      setDensity: (density) => { applyUiPrefs(get().theme, density); set({ density }); },
      cycleDensity: () => get().setDensity(DENSITIES[(DENSITIES.indexOf(get().density) + 1) % DENSITIES.length]),
      toggleSidebar: () => set({ sidebarCollapsed: !get().sidebarCollapsed }),
      toggleFavorite: (card) => set({ favorites: get().favorites.includes(card) ? get().favorites.filter((c) => c !== card) : [...get().favorites, card] }),
    }),
    {
      name: 'multicore-web-ui',
      onRehydrateStorage: () => (s) => { if (s) applyUiPrefs(s.theme, s.density); },
    },
  ),
);

/** Compatibilidade com o código anterior. */
export function useTheme() {
  const theme = useUiPrefs((s) => s.theme);
  const cycleTheme = useUiPrefs((s) => s.cycleTheme);
  return { dark: theme !== 'light', toggle: cycleTheme };
}
