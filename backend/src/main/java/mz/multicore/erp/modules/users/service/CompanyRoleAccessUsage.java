package mz.multicore.erp.modules.users.service;

import mz.multicore.erp.modules.authorization.service.CompanyRoleUsage;
import mz.multicore.erp.modules.users.repository.AppUserCompanyAccessRepository;
import org.springframework.stereotype.Component;

/** Counts the company accesses that use one of the company's own roles. */
@Component
public class CompanyRoleAccessUsage implements CompanyRoleUsage {

    private final AppUserCompanyAccessRepository accessRepository;

    public CompanyRoleAccessUsage(AppUserCompanyAccessRepository accessRepository) {
        this.accessRepository = accessRepository;
    }

    @Override
    public long countUsers(Long companyRoleId) {
        return accessRepository.countByCompanyRoleId(companyRoleId);
    }
}
