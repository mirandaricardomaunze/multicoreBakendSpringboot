package mz.multicore.erp.gui.users;

import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO;
import mz.multicore.erp.modules.authorization.dto.PermissionMatrixDTO.PermissionAreaDTO;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Pure rules of the permission matrix (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.6). */
final class RolePermissions {

    private RolePermissions() {
    }

    /** Key of a cell, as the server stores it. */
    static String key(PermissionAreaDTO area, String actionKey) {
        return area.key() + "." + actionKey;
    }

    static boolean differs(String key, Set<String> granted, Set<String> base) {
        return granted.contains(key) != base.contains(key);
    }

    static int countGranted(PermissionMatrixDTO matrix, Set<String> granted) {
        return (int) grantableKeys(matrix).filter(granted::contains).count();
    }

    static int countDifferences(PermissionMatrixDTO matrix, Set<String> granted, Set<String> base) {
        return (int) grantableKeys(matrix).filter(key -> differs(key, granted, base)).count();
    }

    /** The base role a company role started from. */
    static Optional<CompanyRoleDTO> originOf(CompanyRoleDTO role, List<CompanyRoleDTO> roles) {
        return roles.stream().filter(other -> other.builtIn() && other.baseRole().equals(role.baseRole())).findFirst();
    }

    /** What a company role can open; the other areas belong to the administrator whatever the role says. */
    private static Stream<String> grantableKeys(PermissionMatrixDTO matrix) {
        return matrix.areas().stream().filter(area -> !area.administratorOnly())
                .flatMap(area -> area.actions().stream().map(action -> key(area, action)));
    }
}
