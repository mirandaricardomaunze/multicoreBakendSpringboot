package mz.multicore.erp.modules.authorization.model;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * The base roles every company has, from the least to the most powerful (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.2).
 * They are never edited: a company that needs something different creates its own role from one of them.
 */
public enum BuiltInRole {

    EMPLOYEE("Funcionário", BuiltInRoleGrants.EMPLOYEE),
    SELLER("Vendedor", BuiltInRoleGrants.SELLER),
    MANAGER("Gestor", BuiltInRoleGrants.MANAGER),
    ADMIN("Administrador", BuiltInRoleGrants.ADMIN);

    private final String label;
    private final Set<Permission> permissions;

    BuiltInRole(String label, Set<Permission> permissions) {
        this.label = label;
        this.permissions = permissions;
    }

    /** The base role with this code, in any case; empty when there is none, so an unknown code never grants anything. */
    public static Optional<BuiltInRole> find(String code) {
        return code == null ? Optional.empty()
                : Arrays.stream(values()).filter(role -> role.name().equalsIgnoreCase(code.trim())).findFirst();
    }

    /** The least powerful role with this permission; the administrator has them all. */
    public static BuiltInRole lowestWith(Permission permission) {
        return Arrays.stream(values()).filter(role -> role.permissions.contains(permission)).findFirst().orElse(ADMIN);
    }

    /** Text shown to the user. */
    public String label() {
        return label;
    }

    /** Everything this role may do. */
    public Set<Permission> permissions() {
        return permissions;
    }
}
