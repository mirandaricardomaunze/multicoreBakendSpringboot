package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.model.StockMovement;
import mz.multicore.erp.modules.inventory.repository.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Read port for the stock movement ledger for the other modules
 * (docs/MODULE_DECOUPLING_SPEC.md §2). Movements are only recorded through {@link StockMovementService}.
 */
@Service
@Transactional(readOnly = true)
public class StockMovementLookup {

    private final StockMovementRepository movementRepository;

    public StockMovementLookup(StockMovementRepository movementRepository) {
        this.movementRepository = movementRepository;
    }

    /** Movements of the company warehouses, from newest to oldest. */
    public List<StockMovement> listForCompany(Long companyId) {
        return movementRepository.findByCompanyId(companyId);
    }

    /** IDs of the items that already have some movement in the warehouse (initial stock is only allowed without movements). */
    public Set<Long> listProductIdsWithMovements(Long warehouseId) {
        return Set.copyOf(movementRepository.findProductIdsByWarehouseId(warehouseId));
    }
}
