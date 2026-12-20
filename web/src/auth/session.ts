/**
 * Sessão autenticada — equivalente ao `DesktopSession` do desktop.
 * Guardada em sessionStorage (fecha com o separador) e expira na data devolvida pelo backend (8 h).
 */
import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import type { CompanyAccess, LoginResponse } from '@/contracts/generated';

export type Role = 'ADMIN' | 'MANAGER' | 'SELLER' | string;

export interface SessionState {
  token: string | null;
  expiresAt: string | null;
  username: string | null;
  displayName: string | null;
  superAdmin: boolean;
  companies: CompanyAccess[];
  activeCompanyId: number | null;
  /** Mensagem mostrada no ecrã de login depois de a sessão expirar. */
  expiredMessage: string | null;
  signIn: (r: LoginResponse) => void;
  selectCompany: (id: number) => void;
  signOut: () => void;
  expire: () => void;
}

export const useSession = create<SessionState>()(
  persist(
    (set, get) => ({
      token: null,
      expiresAt: null,
      username: null,
      displayName: null,
      superAdmin: false,
      companies: [],
      activeCompanyId: null,
      expiredMessage: null,
      signIn: (r) => {
        const companies = r.companies ?? [];
        set({
          token: r.token ?? null,
          expiresAt: r.expiresAt ?? null,
          username: r.username ?? null,
          displayName: r.displayName ?? r.username ?? null,
          superAdmin: !!r.superAdmin,
          companies,
          activeCompanyId: companies.length === 1 ? (companies[0].id ?? null) : null,
          expiredMessage: null,
        });
      },
      selectCompany: (id) => {
        if (!get().companies.some((c) => c.id === id)) {
          throw new Error('A empresa seleccionada não pertence ao utilizador.');
        }
        set({ activeCompanyId: id });
      },
      signOut: () =>
        set({ token: null, expiresAt: null, username: null, displayName: null, superAdmin: false, companies: [], activeCompanyId: null }),
      expire: () =>
        set({
          token: null, expiresAt: null, companies: [], activeCompanyId: null, superAdmin: false,
          expiredMessage: 'A sessão terminou (8 horas ou revogada). Entre novamente.',
        }),
    }),
    {
      name: 'multicore-web-session',
      storage: createJSONStorage(() => sessionStorage),
      partialize: (s) => ({
        token: s.token, expiresAt: s.expiresAt, username: s.username, displayName: s.displayName,
        superAdmin: s.superAdmin, companies: s.companies, activeCompanyId: s.activeCompanyId,
      }),
      onRehydrateStorage: () => (state) => {
        if (state?.expiresAt && new Date(state.expiresAt).getTime() < Date.now()) state.expire();
      },
    },
  ),
);

/** Empresa e perfil activos (o perfil decide o menu, como no desktop). */
export function useActiveCompany() {
  return useSession((s) => s.companies.find((c) => c.id === s.activeCompanyId) ?? null);
}

export function useActiveRole(): Role | null {
  const c = useActiveCompany();
  return c?.role ? c.role.toUpperCase() : null;
}

export const isManagerRole = (role: Role | null) => role === 'ADMIN' || role === 'MANAGER';
