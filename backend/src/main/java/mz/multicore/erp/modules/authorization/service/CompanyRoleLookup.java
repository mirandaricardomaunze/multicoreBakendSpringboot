package mz.multicore.erp.modules.authorization.service;

import mz.multicore.erp.modules.authorization.dto.CompanyRoleDTO;
import mz.multicore.erp.modules.authorization.model.CompanyRole;
import mz.multicore.erp.modules.authorization.model.CompanyRoleRules;
import mz.multicore.erp.modules.authorization.repository.CompanyRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Read port for a company's own roles, for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2). */
@Service
public class CompanyRoleLookup {

    private final CompanyRoleRepository repository;

    public CompanyRoleLookup(CompanyRoleRepository repository) {
        this.repository = repository;
    }

    /** One of the company's own roles; refused when the company has no such role. */
    @Transactional(readOnly = true)
    public CompanyRoleDTO require(Long companyId, Long roleId) {
        return repository.findByIdAndCompanyId(roleId, companyId).map(CompanyRoleMapper::toDTO)
                .orElseThrow(CompanyRoleRules::notFound);
    }

    @Transactional(readOnly = true)
    public Optional<String> findName(Long companyId, Long roleId) {
        return repository.findByIdAndCompanyId(roleId, companyId).map(CompanyRole::getName);
    }
}
