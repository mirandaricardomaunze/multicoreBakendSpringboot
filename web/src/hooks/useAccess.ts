/**
 * The signed-in user of the session (SignedInUser / CurrentUserContext on the desktop).
 * Single source of the role checks: pages never compare roles themselves.
 */
import { isManagerRole, useActiveRole, useSession } from '@/auth/session';

/** Active company, or 0 while none is chosen. */
export function useCompanyId(): number {
  return useSession((s) => s.activeCompanyId ?? 0);
}
/** SignedInUser.isAdmin(): the platform super administrator also counts. */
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
/**
 * Whether the profile issues invoices, delivery guides and stock transfers (decision 2026-12-31): managers and sellers.
 * The server decides what needs approval (a seller's big invoice, every guide and transfer), never the screen.
 */
export function useCanIssueSalesDocuments(): boolean {
  const manager = useIsManager();
  return manager || useIsSeller();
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
