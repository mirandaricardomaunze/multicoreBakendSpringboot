package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.SelfApprovalDeniedException;

/**
 * Segregation of duties (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.2): whoever creates a document does not approve
 * it, nor refuse its approval, unless they are an administrator. Pure rule: it receives the creator and the approver
 * and does not check whether the approver's role may approve at all, which stays with {@link PermissionGuard}.
 */
public final class SegregationOfDuties {

    private SegregationOfDuties() {
    }

    /** A legacy document without a real creator may be approved by any manager. */
    public static boolean mayApprove(String creator, UserSession approver) {
        return PermissionGuard.isAdminRole(approver.role())
                || !CreatorStamp.isCreatedBy(creator, approver.username());
    }

    /** Entry point for every approvable document, whatever its type. */
    public static void requireMayApprove(ApprovableDocument document, UserSession approver) {
        requireMayApprove(document.getCreatedBy(), approver);
    }

    /** Refused with HTTP 403 when the approver created the document. */
    public static void requireMayApprove(String creator, UserSession approver) {
        if (!mayApprove(creator, approver)) {
            throw new SelfApprovalDeniedException();
        }
    }
}
