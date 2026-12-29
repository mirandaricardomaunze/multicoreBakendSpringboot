package mz.multicore.erp.gui.users;

import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.users.dto.AppUserDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A role a user has or may be given: a base role, or one of the company's own.
 *
 * @param companyRoleId null for a base role
 */
record UserRoleOption(String baseRole, Long companyRoleId, String label) {

    private static final List<String> BASE_ROLES = List.of("SELLER", "EMPLOYEE", "MANAGER", "ADMIN");
    /** Shown while the name of the role is not known. */
    private static final String UNNAMED_COMPANY_ROLE = "Perfil da empresa";

    static UserRoleOption of(AppUserDTO user, List<CompanyRoleDTO> roles) {
        if (user.companyRoleId() == null) return ofBaseRole(user.role() == null ? BASE_ROLES.get(0) : user.role());
        return roles.stream().filter(role -> user.companyRoleId().equals(role.id())).findFirst()
                .map(UserRoleOption::ofCompanyRole)
                .orElseGet(() -> new UserRoleOption(user.role(), user.companyRoleId(), UNNAMED_COMPANY_ROLE));
    }

    /** What the administrator may choose; a new user (null) starts with a base role, as the server requires. */
    static List<UserRoleOption> choicesFor(AppUserDTO user, List<CompanyRoleDTO> roles) {
        List<UserRoleOption> choices = new ArrayList<>();
        BASE_ROLES.forEach(code -> choices.add(ofBaseRole(code)));
        if (user == null) return choices;
        roles.stream().filter(role -> !role.builtIn()).map(UserRoleOption::ofCompanyRole).forEach(choices::add);
        UserRoleOption current = of(user, roles);
        if (!choices.contains(current)) choices.add(current);
        return choices;
    }

    /** Whether it has the authority of a base Manager or Administrator, which a company role never gives. */
    boolean isManagement() {
        return companyRoleId == null && ("ADMIN".equals(baseRole) || "MANAGER".equals(baseRole));
    }

    private static UserRoleOption ofBaseRole(String code) {
        String baseRole = code.trim().toUpperCase(Locale.ROOT);
        return new UserRoleOption(baseRole, null, UIHelper.humanRole(baseRole));
    }

    private static UserRoleOption ofCompanyRole(CompanyRoleDTO role) {
        return new UserRoleOption(role.baseRole(), role.id(), role.name());
    }
}
