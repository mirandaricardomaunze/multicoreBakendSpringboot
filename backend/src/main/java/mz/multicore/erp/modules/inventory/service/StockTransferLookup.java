package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.model.StockTransfer;
import mz.multicore.erp.modules.inventory.repository.StockTransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for transfers between warehouses for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). The transfer lifecycle goes through
 * {@link StockTransferService}. The returned entities never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class StockTransferLookup {

    private final StockTransferRepository transferRepository;

    public StockTransferLookup(StockTransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    /** Company transfers, from newest to oldest. */
    public List<StockTransfer> listForCompany(Long companyId) {
        return transferRepository.findByCompanyId(companyId);
    }
}
