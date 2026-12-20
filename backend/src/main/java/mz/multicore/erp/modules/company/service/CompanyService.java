package mz.multicore.erp.modules.company.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.architecture.security.TenantAccessService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Company records and the switch of the active company, which checks the user's access to the target company
 * first.
 */
@Service
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final TenantAccessService tenantAccessService;

    public CompanyService(CompanyRepository companyRepository, TenantAccessService tenantAccessService) {
        this.companyRepository = companyRepository;
        this.tenantAccessService = tenantAccessService;
    }

    @Transactional(readOnly = true)
    public List<Company> getAllCompanies() {
        return tenantAccessService.getAccessibleCompanies(CurrentUserContext.getUsername());
    }

    @Transactional(readOnly = true)
    public Company getCompanyById(Long id) {
        tenantAccessService.requireAccess(CurrentUserContext.getUsername(), id);
        return companyRepository.findById(id)
                .orElseThrow(() -> new BusinessRuleException("Empresa não encontrada."));
    }

    /**
     * Resolves the active tenant's company for associations between aggregates.
     * Keeps Repository access inside the company domain.
     */
    @Transactional(readOnly = true)
    public Company getCurrentCompanyReference(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new BusinessRuleException("Empresa não encontrada."));
    }

    /**
     * Write command for the other modules (platform, warehouses, seeders): they save the company
     * through here, never through {@link CompanyRepository} (docs/MODULE_DECOUPLING_SPEC.md §2).
     */
    @Transactional
    public Company saveCompany(Company company) {
        return companyRepository.save(company);
    }

    public void selectCompany(Long id) {
        tenantAccessService.selectCompany(id);
    }
}
