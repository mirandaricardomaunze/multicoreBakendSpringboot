package mz.multicore.erp.architecture.security;

import jakarta.servlet.http.HttpServletRequest;
import mz.multicore.erp.modules.authorization.model.BuiltInRole;
import mz.multicore.erp.modules.authorization.model.GrantedAccess;
import mz.multicore.erp.modules.authorization.service.CompanyRoleAccessService;
import mz.multicore.erp.modules.users.model.AppUser;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Optional;

/**
 * Decides whether a user may make a request in a company and which role the services see while it runs. Base roles
 * follow {@link ApiRolePolicy}; a company's own role follows its permissions (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4).
 */
@Component
public class RequestRoleResolver {

    private final CompanyRoleAccessService companyRoles;

    public RequestRoleResolver(CompanyRoleAccessService companyRoles) {
        this.companyRoles = companyRoles;
    }

    /** The user with the role for this request; empty when it is refused. */
    Optional<UserSession> resolve(HttpServletRequest request, AppUser user, Long companyId) {
        Optional<Long> companyRole = user.findCompanyRoleId(companyId);
        if (companyRole.isEmpty()) {
            return Optional.ofNullable(user.getRoleForCompany(companyId))
                    .filter(role -> ApiRolePolicy.allows(role, request.getMethod(), request.getRequestURI()))
                    .map(role -> new UserSession(user.getUsername(), role));
        }
        String route = String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        return companyRoles.accessFor(companyId, companyRole.get(), request.getMethod(), route)
                .map(access -> ownRoleSession(user.getUsername(), access));
    }

    private static UserSession ownRoleSession(String username, GrantedAccess access) {
        return new UserSession(username, roleSeenByServices(access.level()), access.permissions());
    }

    /** Only the base role is an administrator: an own role is limited to the operation it was granted. */
    private static String roleSeenByServices(BuiltInRole level) {
        return level == BuiltInRole.ADMIN ? PermissionGuard.DELEGATED_ADMIN_ROLE : level.name();
    }
}
