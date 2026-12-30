package mz.multicore.erp.modules.platform.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.authorization.model.LastAdministratorRule;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.platform.dto.GrantAccessRequest;
import mz.multicore.erp.modules.platform.dto.PlatformUserDTO;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.model.AppUserCompanyAccess;
import mz.multicore.erp.modules.users.model.UserRole;
import mz.multicore.erp.modules.users.service.AppUserCommandService;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.springframework.stereotype.Component;

/**
 * Grants and revokes a user's access to companies on behalf of the platform administrator. A company must always
 * keep at least one administrator.
 */
@Component
public class PlatformUserAccessService {

    private final AppUserLookup userLookup;
    private final AppUserCommandService userCommands;
    private final PlatformUserAccountService accountService;

    public PlatformUserAccessService(AppUserLookup userLookup,
                                     AppUserCommandService userCommands,
                                     PlatformUserAccountService accountService) {
        this.userLookup = userLookup;
        this.userCommands = userCommands;
        this.accountService = accountService;
    }

    public PlatformUserDTO grantAccess(String username, GrantAccessRequest request) {
        AppUser user = accountService.requireUser(username);
        Company company = accountService.requireCompany(request.companyId());
        String role = UserRole.normalize(request.role());
        requireAnotherAdministrator(user, company.getId(), role);
        user.grantCompany(company, role);
        userCommands.saveUser(user);
        accountService.audit(username, "PLATFORM_USER_GRANT",
                "Acesso a '" + company.getName() + "' como " + role + ".");
        return accountService.toDto(user);
    }

    public PlatformUserDTO revokeAccess(String username, Long companyId) {
        AppUser user = accountService.requireUser(username);
        Company company = accountService.requireCompany(companyId);
        requireAnotherAdministrator(user, companyId, null);
        if (!user.revokeCompany(companyId)) {
            throw new BusinessRuleException("O utilizador não tem acesso a essa empresa.");
        }
        userCommands.saveUser(user);
        accountService.audit(username, "PLATFORM_USER_REVOKE", "Acesso a '" + company.getName() + "' revogado.");
        return accountService.toDto(user);
    }

    /** @param nextRole null when the user loses access to the company */
    private void requireAnotherAdministrator(AppUser user, Long companyId, String nextRole) {
        String currentRole = user.findCompanyAccess(companyId).map(AppUserCompanyAccess::getRole).orElse(null);
        LastAdministratorRule.requireAnotherAdministrator(user.isActive(), currentRole, nextRole,
                () -> userLookup.countActiveByCompanyAndRole(companyId, UserRole.ADMIN.name()));
    }
}
