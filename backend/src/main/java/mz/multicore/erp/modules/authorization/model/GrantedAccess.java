package mz.multicore.erp.modules.authorization.model;

import java.util.Set;

/**
 * An accepted request of a user with a company's own role.
 *
 * @param level       the base role the services treat the request as
 * @param permissions everything the role grants, for what a service shows or accepts beyond the operation itself
 */
public record GrantedAccess(BuiltInRole level, Set<Permission> permissions) {
}
