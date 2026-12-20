package mz.multicore.erp.modules.purchases.service;

import mz.multicore.erp.modules.purchases.model.BusinessUnit;
import mz.multicore.erp.modules.purchases.repository.BusinessUnitRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Read port for business lines, for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Returns {@link Optional}: each consumer keeps its own "not found" message, already covered by tests.
 * The entity is only for JPA relations inside the backend and never leaves to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class BusinessUnitLookup {

    private final BusinessUnitRepository businessUnitRepository;

    public BusinessUnitLookup(BusinessUnitRepository businessUnitRepository) {
        this.businessUnitRepository = businessUnitRepository;
    }

    /** Business line of the company, if it exists. */
    public Optional<BusinessUnit> findForCompany(Long id, Long companyId) {
        return id == null ? Optional.empty() : businessUnitRepository.findByIdAndCompanyId(id, companyId);
    }
}
