package mz.multicore.erp.modules.users.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.users.model.AppUser;

/**
 * The password, PIN, name and status apply across all of the account's companies. Whoever changes them must
 * administer all of them: otherwise an administrator would take over access to companies that are not theirs.
 */
final class SharedAccountGuard {

    private SharedAccountGuard() {}

    static boolean controlsAccount(AppUser target, AppUser actor, Long companyId) {
        return target.getCompanyAccesses().stream()
                .map(access -> access.getCompany().getId())
                .filter(id -> !id.equals(companyId))
                .allMatch(id -> actor != null && actor.findCompanyAccess(id)
                        .filter(access -> "ADMIN".equalsIgnoreCase(access.getRole())).isPresent());
    }

    static void requireControlledAccount(AppUser target, AppUser actor, Long companyId) {
        if (!controlsAccount(target, actor, companyId)) {
            throw new BusinessRuleException("Esta conta também pertence a outra empresa. "
                    + "Só o administrador da plataforma a pode alterar.");
        }
    }
}
