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
/**
 * Whether the profile may change, delete, cancel, void or approve records (decision 2026-12-26). A seller only
 * creates sales documents (POS sale, quotation and its conversion to an order, order, new client, pick-up slip): the
 * server refuses everything else (SellerWritePolicy), so those buttons are not shown to a seller.
 */
export function useCanChangeRecords(): boolean {
  return !useIsSeller();
}
export function useUsername(): string | null {
  return useSession((s) => s.username) ?? null;
}

const SELF_APPROVAL_REASON = 'Criado por si: tem de ser aprovado por outro Gestor ou por um Administrador.';
/**
 * Why the signed-in user may not approve nor reject a document, given its creator, or null when nothing stops them
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.6). It goes in `disabledReason`; the server enforces the rule.
 */
export function useSelfApproval(): (creator?: string | null) => string | null {
  const admin = useIsAdmin();
  const me = useUsername()?.trim().toLowerCase();
  return (creator) => (!admin && !!me && creator?.trim().toLowerCase() === me ? SELF_APPROVAL_REASON : null);
}
