/**
 * Contexto do utilizador na sessão (SignedInUser / CurrentUserContext do desktop).
 * Fonte única das verificações de papel — as páginas nunca comparam papéis à mão.
 */
import { isManagerRole, useActiveRole, useSession } from '@/auth/session';

/** Empresa activa (0 quando ainda não há empresa escolhida). */
export function useCompanyId(): number {
  return useSession((s) => s.activeCompanyId ?? 0);
}
/** SignedInUser.isAdmin() — o super-administrador da plataforma também conta. */
export function useIsAdmin(): boolean {
  const role = useActiveRole();
  const superAdmin = useSession((s) => s.superAdmin);
  return superAdmin || role === 'ADMIN';
}
/** SignedInUser.isManagerOrAdmin(). */
export function useIsManager(): boolean {
  const role = useActiveRole();
  const superAdmin = useSession((s) => s.superAdmin);
  return superAdmin || isManagerRole(role);
}
export function useIsSeller(): boolean {
  return useActiveRole() === 'SELLER';
}
export function useUsername(): string | null {
  return useSession((s) => s.username) ?? null;
}
