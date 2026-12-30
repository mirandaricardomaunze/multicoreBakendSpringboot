package mz.multicore.erp.modules.authorization.dto;

import java.util.Set;

/**
 * A role the administrator can see (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5): a base role or one of the company's own.
 *
 * @param id          null for a base role, which is never edited
 * @param baseRole    the base role itself, or the one a company role started from
 * @param permissions keys of everything the role may do, such as {@code orders.approve}
 */
public record CompanyRoleDTO(Long id, String name, String baseRole, boolean builtIn, Set<String> permissions) {
}
