package mz.multicore.erp.modules.authorization.dto;

import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Creates a company role from a base role.
 *
 * @param permissions keys of everything the role may do; null keeps exactly the permissions of the base role
 */
public record CreateCompanyRoleRequest(@Size(max = 255) String name, @Size(max = 255) String baseRole,
                                       @Size(max = 1_000) Set<@Size(max = 255) String> permissions) {
}
