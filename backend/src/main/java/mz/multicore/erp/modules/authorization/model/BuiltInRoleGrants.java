package mz.multicore.erp.modules.authorization.model;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static mz.multicore.erp.modules.authorization.model.PermissionAction.APPROVE;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.CREATE;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.EXPORT;
import static mz.multicore.erp.modules.authorization.model.PermissionAction.VIEW;

/** The permissions of each {@link BuiltInRole}; each role adds to the previous one. */
final class BuiltInRoleGrants {

    /** Own payslips, own vacations and stock counting belong to every user and are not permissions. */
    static final Set<Permission> EMPLOYEE = Set.of(new Permission(PermissionArea.SUBSCRIPTION, VIEW));

    /**
     * Sells and creates sales documents; never edits, cancels or approves (decision 2026-12-26). Since 2026-12-31 a
     * seller also invoices, issues delivery guides and creates stock transfers, each decided by a manager when needed.
     */
    static final Set<Permission> SELLER = union(EMPLOYEE,
            grant(VIEW,
                    PermissionArea.DASHBOARD, PermissionArea.CLIENTS, PermissionArea.CRM, PermissionArea.QUOTATIONS,
                    PermissionArea.ORDERS, PermissionArea.INVOICES, PermissionArea.ADVANCES, PermissionArea.PROJECTS,
                    PermissionArea.CUSTOM_ORDERS, PermissionArea.CONSIGNMENTS, PermissionArea.PICKUPS,
                    PermissionArea.PROMOTIONS, PermissionArea.PRICE_LISTS, PermissionArea.POS, PermissionArea.PRODUCTS,
                    PermissionArea.INVENTORY, PermissionArea.EXPIRY, PermissionArea.BULK_STOCK,
                    PermissionArea.WEIGHBRIDGE, PermissionArea.RETURNABLES, PermissionArea.BUTCHERY,
                    PermissionArea.RECIPES, PermissionArea.PRODUCTION_PLANS, PermissionArea.COMPANY_SETTINGS,
                    PermissionArea.DELIVERY_GUIDES, PermissionArea.STOCK_TRANSFERS),
            grant(CREATE,
                    PermissionArea.CLIENTS, PermissionArea.QUOTATIONS, PermissionArea.ORDERS, PermissionArea.PICKUPS,
                    PermissionArea.POS, PermissionArea.INVOICES, PermissionArea.DELIVERY_GUIDES,
                    PermissionArea.STOCK_TRANSFERS),
            // Receipts can be printed by a seller, although only management lists them.
            grant(EXPORT,
                    PermissionArea.CLIENTS, PermissionArea.QUOTATIONS, PermissionArea.ORDERS, PermissionArea.INVOICES,
                    PermissionArea.RECEIPTS, PermissionArea.POS, PermissionArea.PRODUCTS, PermissionArea.INVENTORY,
                    PermissionArea.DELIVERY_GUIDES, PermissionArea.STOCK_TRANSFERS));

    private static final Set<PermissionArea> ADMIN_AREAS = EnumSet.of(
            PermissionArea.PERMISSION_DENIALS, PermissionArea.ONLINE_SHOP, PermissionArea.USERS, PermissionArea.ROLES,
            PermissionArea.INTEGRATIONS, PermissionArea.DATA_IMPORT, PermissionArea.BACKUP);

    /** Areas that management reads and only the administrator changes. */
    private static final Set<PermissionArea> ADMIN_WRITE_AREAS = EnumSet.of(
            PermissionArea.DOCUMENT_SETTINGS, PermissionArea.EXCHANGE_RATES, PermissionArea.SUBSCRIPTION);

    private static final Set<Permission> ADMIN_APPROVALS =
            grant(APPROVE, PermissionArea.AI_ASSISTANT, PermissionArea.PERFORMANCE);

    static final Set<Permission> MANAGER = catalogWhere(permission -> !isAdminOnly(permission));

    static final Set<Permission> ADMIN = catalogWhere(permission -> true);

    private BuiltInRoleGrants() {
    }

    private static boolean isAdminOnly(Permission permission) {
        return ADMIN_AREAS.contains(permission.area())
                || (ADMIN_WRITE_AREAS.contains(permission.area()) && permission.action() != VIEW)
                || ADMIN_APPROVALS.contains(permission);
    }

    private static Set<Permission> grant(PermissionAction action, PermissionArea... areas) {
        return Arrays.stream(areas).map(area -> new Permission(area, action)).collect(Collectors.toUnmodifiableSet());
    }

    @SafeVarargs
    private static Set<Permission> union(Set<Permission>... grants) {
        return Stream.of(grants).flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    }

    private static Set<Permission> catalogWhere(Predicate<Permission> granted) {
        return PermissionCatalog.all().stream().filter(granted).collect(Collectors.toUnmodifiableSet());
    }
}
