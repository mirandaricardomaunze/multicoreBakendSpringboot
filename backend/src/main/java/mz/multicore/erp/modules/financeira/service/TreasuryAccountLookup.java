package mz.multicore.erp.modules.financeira.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.financeira.model.TreasuryAccount;
import mz.multicore.erp.modules.financeira.repository.TreasuryAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for treasury accounts, for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Opening accounts goes through {@link TreasuryAccountProvisioningService} and movements through
 * {@link FinanceService}. The entities returned are only for use inside the backend.
 */
@Service
@Transactional(readOnly = true)
public class TreasuryAccountLookup {

    private static final String NOT_FOUND = "Conta de tesouraria não encontrada.";

    private final TreasuryAccountRepository accountRepository;

    public TreasuryAccountLookup(TreasuryAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    /** Account of the given company; fails if it does not exist or belongs to another company. */
    public TreasuryAccount requireForCompany(Long id, Long companyId) {
        if (id == null || companyId == null) {
            throw new BusinessRuleException(NOT_FOUND);
        }
        return accountRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
    }

    /** The company's treasury accounts, ordered by name. */
    public List<TreasuryAccount> listForCompany(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return accountRepository.findByCompanyIdOrderByName(companyId);
    }
}
