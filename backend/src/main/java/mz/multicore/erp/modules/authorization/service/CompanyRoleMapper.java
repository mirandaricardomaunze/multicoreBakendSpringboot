package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.CompanyRole;
import mz.multicore.erp.modules.authorization.model.Permission;

import java.util.Set;
import java.util.stream.Collectors;

/** Turns roles into what leaves the module. */
final class CompanyRoleMapper {

    private CompanyRoleMapper() {
    }

    /** A base role has no id, so there is no way to change it. */
    static CompanyRoleDTO toDTO(BuiltInRole role) {
        return new CompanyRoleDTO(null, role.label(), role.name(), true, keys(role.permissions()));
    }

    static CompanyRoleDTO toDTO(CompanyRole role) {
        return new CompanyRoleDTO(role.getId(), role.getName(), role.getBaseRole().name(), false,
                keys(role.permissions()));
    }

    private static Set<String> keys(Set<Permission> permissions) {
        return permissions.stream().map(Permission::key).collect(Collectors.toUnmodifiableSet());
    }
}
