package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.modules.authorization.model.CompanyRole;
import mz.multicore.erp.modules.authorization.model.GrantedAccess;
import mz.multicore.erp.modules.authorization.repository.CompanyRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Decides the requests of users with a company's own role (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §5.4). The role is
 * read on every request, so a permission switched off stops working at once, without a new sign-in.
 */
@Service
public class CompanyRoleAccessService {

    private final CompanyRoleRepository repository;
    private final RoutePermissionCatalog routes;

    public CompanyRoleAccessService(CompanyRoleRepository repository, RoutePermissionCatalog routes) {
        this.repository = repository;
        this.routes = routes;
    }

    /** What the role grants to this request; empty when refused, as is a route or role that is unknown. */
    @Transactional(readOnly = true)
    public Optional<GrantedAccess> accessFor(Long companyId, Long roleId, String method, String route) {
        return routes.find(method, route).flatMap(needed -> repository.findByIdAndCompanyId(roleId, companyId)
                .map(CompanyRole::permissions)
                .flatMap(granted -> needed.levelFor(granted).map(level -> new GrantedAccess(level, granted))));
    }
}
