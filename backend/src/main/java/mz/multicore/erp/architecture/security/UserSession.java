package mz.multicore.erp.architecture.security;

import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.Permission;

import java.util.Set;

/**
 * Who is making the current request, and with which role.
 *
 * @param ownPermissions what a company's own role grants; null when the user has a base role, whose permissions follow
 *                       from {@code role}
 */
public record UserSession(String username, String role, Set<Permission> ownPermissions) {

    /** A user with a base role. */
    public UserSession(String username, String role) {
        this(username, role, null);
    }

    /** Without a role, or with one that belongs to no company, nothing is granted. */
    boolean has(Permission permission) {
        Set<Permission> granted = ownPermissions != null ? ownPermissions
                : BuiltInRole.find(role).map(BuiltInRole::permissions).orElse(Set.of());
        return granted.contains(permission);
    }
}
