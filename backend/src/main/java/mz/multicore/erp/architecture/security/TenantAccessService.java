package mz.multicore.erp.architecture.security;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.exception.CompanyAccessDeniedException;
import mz.multicore.erp.architecture.exception.PermissionDeniedException;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.users.model.AppUser;
import mz.multicore.erp.modules.users.service.AppUserLookup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class TenantAccessService {

    private final AppUserLookup userLookup;
    private final mz.multicore.erp.modules.subscription.service.SubscriptionService subscriptionService;

    public TenantAccessService(AppUserLookup userLookup) {
        this(userLookup, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public TenantAccessService(AppUserLookup userLookup,
                               mz.multicore.erp.modules.subscription.service.SubscriptionService subscriptionService) {
        this.userLookup = userLookup;
        this.subscriptionService = subscriptionService;
    }

    @Transactional(readOnly = true)
    public AppUser requireActiveUser(String username) {
        if (username == null || username.isBlank()) {
            throw new BusinessRuleException("Utilizador autenticado em falta.");
        }
        AppUser user = userLookup.requireByUsername(username);
        if (!user.isActive()) {
            throw new BusinessRuleException("Utilizador inactivo.");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public AppUser requireSuperAdmin(String username) {
        AppUser user = requireActiveUser(username);
        if (!user.isPlatformAdmin()) {
            throw new PermissionDeniedException("Acesso restrito ao administrador da plataforma.");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public AppUser requireAccess(String username, Long companyId) {
        AppUser user = requireActiveUser(username);
        if (!user.hasCompany(companyId)) {
            throw new CompanyAccessDeniedException("O utilizador não tem acesso à empresa seleccionada.");
        }
        Company company = user.findCompanyAccess(companyId).orElseThrow().getCompany();
        if (!company.isActive() || (subscriptionService != null && !subscriptionService.allowsLogin(companyId))) {
            throw new BusinessRuleException("A empresa está suspensa ou sem assinatura activa.");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public List<Company> getAccessibleCompanies(String username) {
        return requireActiveUser(username).getCompanies().stream()
                .sorted(Comparator.comparing(Company::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public void selectCompany(Long companyId) {
        AppUser user = requireAccess(CurrentUserContext.getUsername(), companyId);
        CurrentUserContext.setCurrentUser(user.getUsername(), user.getRoleForCompany(companyId));
        CurrentUserContext.setCurrentCompanyId(companyId);
    }
}
