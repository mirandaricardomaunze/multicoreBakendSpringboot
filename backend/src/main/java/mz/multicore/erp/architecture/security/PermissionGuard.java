package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;
import mz.multicore.erp.modules.authorization.model.PermissionAction;
import mz.multicore.erp.modules.authorization.model.PermissionArea;

import java.util.Locale;
import java.util.Set;

/**
 * Centralises simple role checks for sensitive rules.
 * What a company grants separately, such as seeing costs, is asked as a permission.
 */
public final class PermissionGuard {

    public static final String SUPERADMIN_ROLE = "SUPERADMIN";

    /**
     * A user with a company's own role, during a request of the administrator's that the role was granted
     * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4). It passes the guard of that operation, but is no administrator:
     * it does not approve its own documents, for example.
     */
    public static final String DELEGATED_ADMIN_ROLE = "DELEGATED_ADMIN";

    private static final Set<String> MANAGER_ROLES = Set.of("MANAGER", "ADMIN", DELEGATED_ADMIN_ROLE);
    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN");
    private static final Set<String> ADMIN_OPERATION_ROLES = Set.of("ADMIN", DELEGATED_ADMIN_ROLE);
    private static final Set<String> MONITORING_ROLES = Set.of("ADMIN", SUPERADMIN_ROLE);
    private static final Set<String> SUPERADMIN_ROLES = Set.of(SUPERADMIN_ROLE);
    private static final Set<String> SELLER_ROLES = Set.of("SELLER", "MANAGER", "ADMIN", DELEGATED_ADMIN_ROLE);
    public static final String MANAGER_OR_ADMIN = "um Gestor ou Administrador";

    private static final Permission VIEW_COSTS = new Permission(PermissionArea.COSTS, PermissionAction.VIEW);
    private static final Permission GRANT_CREDIT = new Permission(PermissionArea.CLIENTS, PermissionAction.GRANT_CREDIT);
    private static final Permission UPDATE_PRODUCTS = new Permission(PermissionArea.PRODUCTS, PermissionAction.UPDATE);
    private static final Permission APPROVE_ORDERS = new Permission(PermissionArea.ORDERS, PermissionAction.APPROVE);
    private static final Permission APPROVE_INVOICES = new Permission(PermissionArea.INVOICES, PermissionAction.APPROVE);

    private PermissionGuard() {
    }

    public static void requireManagerOrAdmin(String operation) {
        requireAny(MANAGER_ROLES, operation, MANAGER_OR_ADMIN);
    }

    public static void requireAdmin(String operation) {
        requireAny(ADMIN_OPERATION_ROLES, operation, "um Administrador");
    }

    /** Same rule as {@link #requireAdmin}, for services with their own refusal message. */
    public static boolean mayDoAdminOperation() {
        return ADMIN_OPERATION_ROLES.contains(normalizedRole());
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

    /** Exactly a seller, who is limited to their own work; not somebody who may do at least what a seller does. */
    public static boolean isSeller() {
        return BuiltInRole.SELLER.name().equals(normalizedRole());
    }

    /** The platform's administrator, who belongs to no company. */
    public static boolean isSuperAdmin() {
        return SUPERADMIN_ROLES.contains(normalizedRole());
    }

    /** Purchase costs and margins ({@code costs.view}); without it a service leaves them out of what it returns. */
    public static boolean mayViewCosts() {
        return CurrentUserContext.getCurrentUser().has(VIEW_COSTS);
    }

    /** Giving a client a credit limit or a payment term ({@code clients.grantCredit}). */
    /** Whoever may not approve orders (a seller) never has one approved by the rules alone: a manager decides it. */
    public static boolean mayApproveOrders() {
        return CurrentUserContext.getCurrentUser().has(APPROVE_ORDERS);
    }

    /** Whoever may not approve invoices (a seller) issues a big invoice only with a manager's approval. */
    public static boolean mayApproveInvoices() {
        return CurrentUserContext.getCurrentUser().has(APPROVE_INVOICES);
    }

    public static boolean mayGrantCredit() {
        return CurrentUserContext.getCurrentUser().has(GRANT_CREDIT);
    }

    /** Changing a product card ({@code products.update}), for example its box composition at a stock entry. */
    public static void requireProductUpdate(String operation) {
        if (!CurrentUserContext.getCurrentUser().has(UPDATE_PRODUCTS)) {
            throw new PermissionDeniedException(operation, MANAGER_OR_ADMIN);
        }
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
