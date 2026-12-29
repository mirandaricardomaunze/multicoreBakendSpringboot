package mz.multicore.erp.modules.users.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.AuthSessionService;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.model.CompanyRoleRules;
import mz.multicore.erp.modules.authorization.model.LastAdministratorRule;
import mz.multicore.erp.modules.authorization.service.CompanyRoleLookup;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.model.AppUserCompanyAccess;
import mz.multicore.erp.modules.users.model.UserRole;
import mz.multicore.erp.modules.users.repository.AppUserCompanyAccessRepository;
import mz.multicore.erp.modules.users.repository.AppUserRepository;

import java.util.Objects;
import java.util.Optional;

/** An account's accesses to each company: grant, change profile and revoke. */
final class UserCompanyAccessOperations {

    private final AppUserRepository appUserRepository;
    private final CompanyLookup companyLookup;
    private final AppUserCompanyAccessRepository companyAccessRepository;
    private final AuditLogService auditLogService;
    private final AuthSessionService authSessionService;
    private final CompanyRoleLookup companyRoles;

    UserCompanyAccessOperations(AppUserRepository appUserRepository, CompanyLookup companyLookup,
                                AppUserCompanyAccessRepository companyAccessRepository,
                                AuditLogService auditLogService, AuthSessionService authSessionService,
                                CompanyRoleLookup companyRoles) {
        this.appUserRepository = appUserRepository;
        this.companyLookup = companyLookup;
        this.companyAccessRepository = companyAccessRepository;
        this.auditLogService = auditLogService;
        this.authSessionService = authSessionService;
        this.companyRoles = companyRoles;
    }

    /** Granting again to somebody who already has access is a change of role, with the same consequences. */
    AppUser grant(AppUser actor, AppUser user, Long companyId, String role) {
        if (actor == null || actor.findCompanyAccess(companyId)
                .filter(access -> "ADMIN".equalsIgnoreCase(access.getRole())).isEmpty()) {
            throw new BusinessRuleException("Só um administrador da empresa de destino pode conceder-lhe acesso.");
        }
        if (user.findCompanyAccess(companyId).isPresent()) {
            return updateRole(user, companyId, role);
        }
        Company company = companyLookup.require(companyId);
        user.grantCompany(company, UserRole.normalize(role));
        return appUserRepository.save(user);
    }

    AppUser updateRole(AppUser user, Long companyId, String role) {
        String normalizedRole = UserRole.normalize(role);
        return changeRole(user, companyId, normalizedRole, null, normalizedRole);
    }

    /** Gives one of the company's own roles; the base role is only where it started and decides nothing. */
    AppUser assignCompanyRole(AppUser user, Long companyId, CompanyRoleDTO role) {
        return changeRole(user, companyId, CompanyRoleRules.baseRoleOfMembers(role.baseRole()).name(), role.id(),
                quoted(role.name()));
    }

    private AppUser changeRole(AppUser user, Long companyId, String nextRole, Long nextOwnRoleId, String nextLabel) {
        AppUserCompanyAccess access = user.findCompanyAccess(companyId)
                .orElseThrow(() -> new BusinessRuleException("O utilizador não pertence à empresa activa."));
        requireAnotherAdministrator(user, companyId, nextRole);

        String oldLabel = labelOf(access, companyId);
        boolean changed = !nextRole.equalsIgnoreCase(access.getRole())
                || !Objects.equals(nextOwnRoleId, access.getCompanyRoleId());
        access.assignRole(nextRole, nextOwnRoleId);
        AppUser saved = appUserRepository.save(user);
        if (changed) {
            if (authSessionService != null) {
                authSessionService.revokeUser(user.getUsername());
            }
            auditIn(companyId, "USER_ROLE_CHANGE", "Perfil do utilizador " + user.getUsername() + " na empresa "
                    + companyId + " alterado de " + oldLabel + " para " + nextLabel);
        }
        return saved;
    }

    /** The name of the company's own role, in quotes, or the code of the base role. */
    private String labelOf(AppUserCompanyAccess access, Long companyId) {
        return Optional.ofNullable(access.getCompanyRoleId())
                .flatMap(ownRoleId -> companyRoles.findName(companyId, ownRoleId))
                .map(UserCompanyAccessOperations::quoted).orElse(access.getRole());
    }

    private static String quoted(String roleName) {
        return "\"" + roleName + "\"";
    }

    /** On a shared account, deactivating affects only this company: the person loses access to it. */
    AppUser removeFromCompany(AppUser user, Long companyId, boolean active) {
        if (active) {
            throw new BusinessRuleException("Esta conta também pertence a outra empresa. "
                    + "Só o administrador da plataforma a pode reactivar.");
        }
        user.revokeCompany(companyId);
        AppUser saved = appUserRepository.save(user);
        if (authSessionService != null) {
            authSessionService.revokeUser(user.getUsername());
        }
        audit("USER_COMPANY_ACCESS_REVOKE", "Removido o acesso de " + user.getUsername() + " à empresa " + companyId);
        return saved;
    }

    private void requireAnotherAdministrator(AppUser user, Long companyId, String nextRole) {
        String currentRole = user.findCompanyAccess(companyId).map(AppUserCompanyAccess::getRole).orElse(null);
        LastAdministratorRule.requireAnotherAdministrator(user.isActive(), currentRole, nextRole,
                () -> companyAccessRepository.countActiveByCompanyIdAndRole(companyId, UserRole.ADMIN.name()));
    }

    /** Records in the trail of the company affected, which may not be the active one. */
    private void auditIn(Long companyId, String action, String details) {
        if (companyId.equals(CurrentUserContext.getCurrentCompanyId())) {
            audit(action, details);
        } else if (auditLogService != null) {
            auditLogService.logEvent(CurrentUserContext.getUsername(), companyId, action, details);
        }
    }

    private void audit(String action, String details) {
        if (auditLogService != null) {
            auditLogService.logCurrent(action, details);
        }
    }
}
