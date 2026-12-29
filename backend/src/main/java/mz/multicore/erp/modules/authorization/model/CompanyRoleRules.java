package mz.multicore.erp.modules.authorization.model;

import mz.multicore.erp.architecture.exception.BusinessRuleException;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/** What makes a company's own role valid (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.3). */
public final class CompanyRoleRules {

    public static final int MAX_NAME_LENGTH = 60;

    private CompanyRoleRules() {
    }

    /** The trimmed name; a base role's name is refused so that nobody mistakes one role for the other. */
    public static String requireName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessRuleException("O nome do perfil é obrigatório.");
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new BusinessRuleException("O nome do perfil tem no máximo " + MAX_NAME_LENGTH + " caracteres.");
        }
        if (Arrays.stream(BuiltInRole.values()).anyMatch(role -> role.label().equalsIgnoreCase(trimmed))) {
            throw nameInUse(trimmed);
        }
        return trimmed;
    }

    public static BusinessRuleException nameInUse(String name) {
        return new BusinessRuleException("Já existe um perfil com o nome \"" + name + "\". Escolha outro nome.");
    }

    /** Also the answer for a role of another company, so that nobody learns that it exists. */
    public static BusinessRuleException notFound() {
        return new BusinessRuleException("Perfil não encontrado nesta empresa.");
    }

    /** A role somebody still has is not deleted, so nobody's access changes without the administrator choosing it. */
    public static void requireUnused(String name, long users) {
        if (users > 0) {
            throw new BusinessRuleException("O perfil \"" + name + "\" está atribuído a "
                    + (users == 1 ? "1 utilizador. Atribua-lhe" : users + " utilizadores. Atribua-lhes")
                    + " outro perfil antes de o apagar.");
        }
    }

    public static BuiltInRole requireBaseRole(String code) {
        return Arrays.stream(BuiltInRole.values()).filter(role -> role.name().equals(code)).findFirst()
                .orElseThrow(() -> new BusinessRuleException("Escolha o perfil de base."));
    }

    /** The base role recorded for users of an own role: one started from the administrator does not make administrators. */
    public static BuiltInRole baseRoleOfMembers(String code) {
        BuiltInRole origin = requireBaseRole(code);
        return origin == BuiltInRole.ADMIN ? BuiltInRole.MANAGER : origin;
    }

    /** The permissions with these keys; one unknown key refuses them all, so a typing error is never saved. */
    public static Set<Permission> requirePermissions(Collection<String> keys) {
        if (keys == null) {
            throw new BusinessRuleException("Indique as permissões do perfil.");
        }
        return keys.stream().map(CompanyRoleRules::requirePermission).collect(Collectors.toUnmodifiableSet());
    }

    private static Permission requirePermission(String key) {
        return PermissionCatalog.find(key)
                .orElseThrow(() -> new BusinessRuleException("Permissão desconhecida: " + key + "."));
    }
}
