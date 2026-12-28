package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.modules.users.model.AppUser;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Entry rules for the manager web portal (PORTAL_GESTOR_SPEC §3.1).
 * The desktop login does not go through here: only requests with the {@code PORTAL} channel.
 */
@Component
public class PortalLoginPolicy {

    public static final String PORTAL_CHANNEL = "PORTAL";
    static final String ROLE_REFUSED_MESSAGE =
            "O portal é só para administradores e gestores. Use o programa da loja.";
    static final String TWO_FACTOR_REFUSED_MESSAGE =
            "Active a verificação em dois passos no programa da loja para usar o portal.";
    static final String COMPANY_REFUSED_MESSAGE =
            "O portal só abre empresas onde é administrador ou gestor.";
    private static final Set<String> PORTAL_ROLES = Set.of("ADMIN", "MANAGER");

    public boolean isPortal(String channel) {
        return channel != null && PORTAL_CHANNEL.equalsIgnoreCase(channel.trim());
    }

    /**
     * PG-01: anyone who is ADMIN or MANAGER in at least one company they already have access to may log in.
     * PG-02: and only with two-step verification already enabled; the code is requested afterwards, as on the desktop.
     */
    public void requireAllowed(AppUser user) {
        if (!allowedPortalRole(user)) {
            throw new BusinessRuleException(ROLE_REFUSED_MESSAGE);
        }
        if (user.getTotpSecret() == null) {
            throw new BusinessRuleException(TWO_FACTOR_REFUSED_MESSAGE);
        }
    }

    /** Companies that enter the portal session: only those where the profile is ADMIN or MANAGER. */
    public boolean allowsCompanyRole(String companyRole) {
        return companyRole != null && PORTAL_ROLES.contains(companyRole.toUpperCase());
    }

    /** PG-06: a portal request only enters a company where the profile is ADMIN or MANAGER. */
    public void requireCompanyRole(String companyRole) {
        if (!allowsCompanyRole(companyRole)) {
            throw new PermissionDeniedException(COMPANY_REFUSED_MESSAGE);
        }
    }

    private boolean allowedPortalRole(AppUser user) {
        return user.getCompanyAccesses().stream().anyMatch(access -> allowsCompanyRole(access.getRole()));
    }
}
