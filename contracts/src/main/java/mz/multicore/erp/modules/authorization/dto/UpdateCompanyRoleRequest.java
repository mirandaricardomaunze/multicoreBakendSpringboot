package mz.multicore.erp.modules.authorization.dto;

import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Renames a company role and replaces its permissions; the base role it started from does not change.
 *
 * @param permissions keys of everything the role may do; an empty set switches everything off
 */
public record UpdateCompanyRoleRequest(@Size(max = 255) String name,
                                       @Size(max = 1_000) Set<@Size(max = 255) String> permissions) {
}
