package mz.multicore.erp.modules.recurring.service;

import mz.multicore.erp.modules.recurring.model.RecurringContract;
import mz.multicore.erp.modules.recurring.repository.RecurringContractRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for recurring billing contracts for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2).
 */
@Service
@Transactional(readOnly = true)
public class RecurringContractLookup {

    private final RecurringContractRepository contractRepository;

    public RecurringContractLookup(RecurringContractRepository contractRepository) {
        this.contractRepository = contractRepository;
    }

    /** The company's contracts with the client already loaded. */
    public List<RecurringContract> listForCompanyWithClient(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return contractRepository.findByCompanyIdWithClient(companyId);
    }
}
