package mz.multicore.erp.modules.company.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Company read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * It is the only point through which a foreign module reads {@link Company}; writes go through
 * {@link CompanyService#saveCompany(Company)}. The returned entity is only for JPA relations
 * inside the backend and never leaves to a Controller.
 */
@Service
@Transactional(readOnly = true)
public class CompanyLookup {

    static final String NOT_FOUND = "Empresa não encontrada.";
    static final String ACTIVE_NOT_FOUND = "Empresa activa não encontrada.";

    private final CompanyRepository companyRepository;

    public CompanyLookup(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    /** Company by id; {@code BusinessRuleException("Empresa não encontrada.")} if it does not exist. */
    public Company require(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    /** Like {@link #require(Long)}, for the session's active company: "Empresa activa não encontrada.". */
    public Company requireActive(Long id) {
        return find(id).orElseThrow(() -> new BusinessRuleException(ACTIVE_NOT_FOUND));
    }

    public Optional<Company> find(Long id) {
        return id == null ? Optional.empty() : companyRepository.findById(id);
    }

    /** JPA reference (proxy, no SELECT) to associate the company with another aggregate. */
    public Company reference(Long id) {
        if (id == null) {
            throw new BusinessRuleException(NOT_FOUND);
        }
        return companyRepository.getReferenceById(id);
    }

    public List<Company> findAll() {
        return companyRepository.findAll();
    }

    public long count() {
        return companyRepository.count();
    }

    public Optional<Company> findByTaxId(String taxId) {
        return taxId == null ? Optional.empty() : companyRepository.findByTaxId(taxId);
    }

    /**
     * DB mutex (pessimistic lock) for invariants created inside a company (e.g. opening a cash register).
     * Only makes sense inside the caller's write transaction, so it requires one.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Company lockForUpdate(Long id) {
        if (id == null) {
            throw new BusinessRuleException(NOT_FOUND);
        }
        return companyRepository.lockById(id).orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }
}
