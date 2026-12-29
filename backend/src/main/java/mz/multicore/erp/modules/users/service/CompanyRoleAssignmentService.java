package mz.multicore.erp.modules.users.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.authorization.service.CompanyRoleLookup;
import mz.multicore.erp.modules.users.model.AppUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gives a user of the active company one of its own roles (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4). */
@Service
public class CompanyRoleAssignmentService {

    private final UserAccountAdministrationService accounts;
    private final CompanyRoleLookup companyRoles;

    public CompanyRoleAssignmentService(UserAccountAdministrationService accounts, CompanyRoleLookup companyRoles) {
        this.accounts = accounts;
        this.companyRoles = companyRoles;
    }

    @Transactional
    public AppUser assign(String username, Long companyRoleId) {
        PermissionGuard.requireAdmin("mudar o perfil de um utilizador");
        return accounts.assignCompanyRole(username,
                companyRoles.require(CurrentUserContext.requireCurrentCompanyId(), companyRoleId));
    }
}
