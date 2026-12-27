package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.PermissionDeniedException;

import java.util.Locale;
import java.util.Set;

/**
 * Centralises simple role checks for sensitive rules.
 * Granular permissions can replace this guard without changing the Services.
 */
public final class PermissionGuard {

    public static final String SUPERADMIN_ROLE = "SUPERADMIN";

    private static final Set<String> MANAGER_ROLES = Set.of("MANAGER", "ADMIN");
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN");
    private static final Set<String> MONITORING_ROLES = Set.of("ADMIN", SUPERADMIN_ROLE);
    private static final Set<String> SUPERADMIN_ROLES = Set.of(SUPERADMIN_ROLE);
    private static final Set<String> SELLER_ROLES = Set.of("SELLER", "MANAGER", "ADMIN");
    public static final String MANAGER_OR_ADMIN = "um Gestor ou Administrador";

    private PermissionGuard() {
    }

    public static void requireManagerOrAdmin(String operation) {
        requireAny(MANAGER_ROLES, operation, MANAGER_OR_ADMIN);
    }

    public static void requireAdmin(String operation) {
        requireAny(ADMIN_ROLES, operation, "um Administrador");
    }

    public static void requireMonitoringAdmin(String operation) {
        requireAny(MONITORING_ROLES, operation, "um Administrador");
    }

    public static void requireSuperAdmin(String operation) {
        requireAny(SUPERADMIN_ROLES, operation, "o administrador da plataforma");
    }

    public static void requireSeller(String operation) {
        requireAny(SELLER_ROLES, operation, MANAGER_OR_ADMIN);
    }

    public static boolean isAdmin() {
        return isAdminRole(CurrentUserContext.getRole());
    }

    static boolean isAdminRole(String role) {
        return ADMIN_ROLES.contains(normalize(role));
    }

    public static boolean isManagerOrAdmin() {
        return MANAGER_ROLES.contains(normalizedRole());
    }

    /** Refused with HTTP 403 and a message that names the operation and whom to ask. */
    private static void requireAny(Set<String> allowedRoles, String operation, String whomToAsk) {
        if (!allowedRoles.contains(normalizedRole())) {
            throw new PermissionDeniedException(operation, whomToAsk);
        }
    }

    private static String normalizedRole() {
        return normalize(CurrentUserContext.getRole());
    }

    private static String normalize(String role) {
        return role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
    }
}
