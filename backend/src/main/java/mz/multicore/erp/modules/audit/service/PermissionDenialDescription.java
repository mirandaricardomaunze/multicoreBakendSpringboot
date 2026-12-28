package mz.multicore.erp.modules.audit.service;

import mz.multicore.erp.architecture.events.PermissionDeniedEvent;

/**
 * Text of a refusal in the audit trail: "GET /api/finance/accounts. Perfil: Funcionário. Repetições no mesmo minuto: 2.
 * Motivo: …". User, company, address and time have their own columns.
 */
final class PermissionDenialDescription {

    /** Together with the fixed text they fit the 1000 characters of the details column. */
    private static final int MAX_PATH = 400;
    private static final int MAX_REASON = 400;

    private PermissionDenialDescription() {}

    static String of(RepeatedDenial entry) {
        PermissionDeniedEvent denial = entry.first();
        String repetitions = entry.repetitions() == 0 ? ""
                : " Repetições no mesmo minuto: " + entry.repetitions() + ".";
        return denial.method() + " " + shortened(denial.path(), MAX_PATH) + ". Perfil: " + roleLabel(denial.role()) + "."
                + repetitions + " Motivo: " + shortened(denial.reason(), MAX_REASON);
    }

    private static String roleLabel(String role) {
        if (role == null || role.isBlank()) {
            return "sem perfil na empresa";
        }
        return switch (role) {
            case "EMPLOYEE" -> "Funcionário";
            case "SELLER" -> "Vendedor";
            case "MANAGER" -> "Gestor";
            case "ADMIN" -> "Administrador";
            default -> role;
        };
    }

    private static String shortened(String text, int maxLength) {
        return text == null || text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }
}
