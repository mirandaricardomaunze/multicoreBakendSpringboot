package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Stock balance read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Read only: any balance change goes through {@link StockMovementService} (ledger), which records the
 * movement, the batches and the balance together. The returned entities are for use inside the backend only
 * and never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class StockLookup {

    private final StockRepository stockRepository;

    public StockLookup(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    /** Balance of the product in the warehouse, if a record exists. */
    public Optional<Stock> find(Long productId, Long warehouseId) {
        if (productId == null || warehouseId == null) {
            return Optional.empty();
        }
        return stockRepository.findByProductIdAndWarehouseId(productId, warehouseId);
    }

    /** Quantity of the product in the warehouse; zero when there is no record. */
    public BigDecimal quantityOf(Long productId, Long warehouseId) {
        return find(productId, warehouseId)
                .map(Stock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    /**
     * Balance of the product in the warehouse with a pessimistic lock, to validate availability before consuming.
     * Only makes sense inside the caller's write transaction, so it requires one.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Stock> findForReservation(Long productId, Long warehouseId) {
        if (productId == null || warehouseId == null) {
            return Optional.empty();
        }
        return stockRepository.findForReservation(productId, warehouseId);
    }

    /** Balances of all company warehouses (with product, warehouse and company loaded). */
    public List<Stock> listForCompany(Long companyId) {
        return stockRepository.findByWarehouseCompanyId(companyId);
    }

    public List<Stock> listForWarehouse(Long warehouseId) {
        return stockRepository.findByWarehouseId(warehouseId);
    }

    public List<Stock> listForProduct(Long productId) {
        return stockRepository.findByProductId(productId);
    }
}
