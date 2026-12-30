package mz.multicore.erp.modules.authorization.model;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.util.function.LongSupplier;

/** Every company keeps at least one active administrator (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.3). */
public final class LastAdministratorRule {

    private LastAdministratorRule() {
    }

    /**
     * Refuses a role change that would take the last active administrator from the company.
     *
     * @param activeUser           an inactive user is not counted, so losing their role changes nothing
     * @param currentRole          role in the company; null when the user has no access to it yet
     * @param nextRole             role after the change; null when the user loses access to the company
     * @param activeAdministrators active administrators before the change; read only when it matters
     */
    public static void requireAnotherAdministrator(boolean activeUser, String currentRole, String nextRole,
                                                   LongSupplier activeAdministrators) {
        boolean losesAdministrator = activeUser && isAdministrator(currentRole) && !isAdministrator(nextRole);
        if (losesAdministrator && activeAdministrators.getAsLong() <= 1) {
            throw new BusinessRuleException("A empresa deve manter pelo menos um administrador.");
        }
    }

    private static boolean isAdministrator(String role) {
        return BuiltInRole.ADMIN.name().equalsIgnoreCase(role);
    }
}
