package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

/**
 * Applies {@link OwnDocumentsScope} to the current user. A document the user may not see answers exactly like one that
 * does not exist (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §7.3), so both cases use {@link #notFound()}.
 */
public final class OwnDocumentsGuard {

    private static final String NOT_FOUND = "Documento não encontrado.";

    private OwnDocumentsGuard() {
    }

    /** What the current user sees; without a user, nothing. */
    public static OwnDocumentsScope scope() {
        return OwnDocumentsScope.of(CurrentUserContext.getCurrentUser());
    }

    public static void requireVisible(String creator) {
        if (!scope().includes(creator)) {
            throw notFound();
        }
    }

    public static BusinessRuleException notFound() {
        return new BusinessRuleException(NOT_FOUND);
    }
}
