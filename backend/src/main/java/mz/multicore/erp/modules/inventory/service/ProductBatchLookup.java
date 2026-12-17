package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.model.ProductBatch;
import mz.multicore.erp.modules.inventory.repository.ProductBatchRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Batch read port for the other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 * Batch quantities only change through {@link StockMovementService} (ledger). The returned entities
 * never leave for a Controller.
 */
@Service
@Transactional(readOnly = true)
public class ProductBatchLookup {

    static final String NOT_FOUND = "Lote não encontrado.";
    static final String NOT_FOUND_IN_COMPANY = "Lote não encontrado nesta empresa.";

    private final ProductBatchRepository batchRepository;

    public ProductBatchLookup(ProductBatchRepository batchRepository) {
        this.batchRepository = batchRepository;
    }

    /**
     * Batch of a company warehouse; {@code "Lote não encontrado."} if it does not exist and
     * {@code "Lote não encontrado nesta empresa."} if it belongs to another company or has no warehouse.
     */
    public ProductBatch requireForCompany(Long batchId, Long companyId) {
        ProductBatch batch = (batchId == null ? Optional.<ProductBatch>empty() : batchRepository.findById(batchId))
                .orElseThrow(() -> new BusinessRuleException(NOT_FOUND));
        if (!belongsTo(batch, companyId)) {
            throw new BusinessRuleException(NOT_FOUND_IN_COMPANY);
        }
        return batch;
    }

    public Optional<ProductBatch> findForCompany(Long batchId, Long companyId) {
        if (batchId == null) {
            return Optional.empty();
        }
        return batchRepository.findById(batchId).filter(b -> belongsTo(b, companyId));
    }

    /** Batch of the product with the nearest expiry date (any warehouse). */
    public Optional<ProductBatch> findEarliestExpiring(Long productId) {
        return productId == null ? Optional.empty()
                : batchRepository.findFirstByProductIdOrderByExpirationDateAsc(productId);
    }

    /** Batch of the product with this number (any warehouse), the one with the nearest expiry date. */
    public Optional<ProductBatch> findByBatchNumber(Long productId, String batchNumber) {
        if (productId == null || batchNumber == null) {
            return Optional.empty();
        }
        return batchRepository.findFirstByProductIdAndBatchNumberOrderByExpirationDateAsc(productId, batchNumber);
    }

    /** Batches of the product in the warehouse that have quantity, in FEFO order. */
    public List<ProductBatch> listAvailableFefo(Long productId, Long warehouseId) {
        return batchRepository.findAvailableFEFO(productId, warehouseId);
    }

    private static boolean belongsTo(ProductBatch batch, Long companyId) {
        return companyId != null && batch.getWarehouse() != null && batch.getWarehouse().getCompany() != null
                && companyId.equals(batch.getWarehouse().getCompany().getId());
    }
}
