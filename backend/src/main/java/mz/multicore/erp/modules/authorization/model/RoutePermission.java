package mz.multicore.erp.modules.authorization.model;

import java.util.Optional;
import java.util.Set;

/**
 * What a request needs from a company's own role (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4).
 *
 * @param permission null when the access does not depend on one
 */
public record RoutePermission(Access access, Permission permission) {

    public enum Access {
        /** Refused without the permission. */
        REQUIRED,
        /** Open to every user; the permission widens what the service shows or accepts. */
        OPTIONAL,
        EVERYONE,
        /** Never granted to a company's own role. */
        RESERVED
    }

    private static final String OPTIONAL_MARK = "?";

    /** Reads {@code orders.approve}, {@code payroll.view?}, {@code everyone} or {@code reserved}. */
    public static RoutePermission parse(String text) {
        if ("everyone".equals(text)) {
            return new RoutePermission(Access.EVERYONE, null);
        }
        if ("reserved".equals(text)) {
            return new RoutePermission(Access.RESERVED, null);
        }
        boolean optional = text.endsWith(OPTIONAL_MARK);
        String key = optional ? text.substring(0, text.length() - OPTIONAL_MARK.length()) : text;
        Permission permission = PermissionCatalog.find(key)
                .orElseThrow(() -> new IllegalArgumentException("Unknown permission: " + key));
        return new RoutePermission(optional ? Access.OPTIONAL : Access.REQUIRED, permission);
    }

    /**
     * The least powerful base role that could make this request with the granted permissions; empty when it is
     * refused. Services check that role, so a granted permission opens its own operation and nothing beyond it.
     */
    public Optional<BuiltInRole> levelFor(Set<Permission> granted) {
        return switch (access) {
            case REQUIRED -> granted.contains(permission) ? Optional.of(BuiltInRole.lowestWith(permission)) : Optional.empty();
            case OPTIONAL -> Optional.of(
                    granted.contains(permission) ? BuiltInRole.lowestWith(permission) : BuiltInRole.EMPLOYEE);
            case EVERYONE -> Optional.of(BuiltInRole.EMPLOYEE);
            case RESERVED -> Optional.empty();
        };
    }
}
