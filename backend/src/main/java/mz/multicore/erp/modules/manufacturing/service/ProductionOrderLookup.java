package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;
import mz.multicore.erp.modules.manufacturing.repository.ProductionOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read port for production orders for other modules (docs/MODULE_DECOUPLING_SPEC.md §2).
 */
@Service
@Transactional(readOnly = true)
public class ProductionOrderLookup {

    private final ProductionOrderRepository productionOrderRepository;

    public ProductionOrderLookup(ProductionOrderRepository productionOrderRepository) {
        this.productionOrderRepository = productionOrderRepository;
    }

    /** The company's production orders, from most recent to oldest. */
    public List<ProductionOrder> listForCompany(Long companyId) {
        if (companyId == null) {
            return List.of();
        }
        return productionOrderRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }
}
