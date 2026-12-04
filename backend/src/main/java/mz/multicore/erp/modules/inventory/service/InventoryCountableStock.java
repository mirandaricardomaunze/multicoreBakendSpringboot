package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.pickup.service.PickupService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * What a physical count will find on the shelf: the system stock plus material already sold and paid but not yet
 * picked up (it left the stock at the sale, yet it is still in the warehouse). Without it every count showed a
 * false surplus and raised the stock. The bulk measurement already does the same.
 */
@Component
public class InventoryCountableStock {

    private final InventoryCountingQueryService queryService;
    private final PickupService pickupService;

    public InventoryCountableStock(InventoryCountingQueryService queryService, @Lazy PickupService pickupService) {
        this.queryService = queryService;
        this.pickupService = pickupService;
    }

    public BigDecimal of(Long companyId, Long productId, Long warehouseId) {
        BigDecimal pending = pickupService == null ? BigDecimal.ZERO : pickupService.pendingQuantity(companyId, productId, warehouseId);
        return queryService.warehouseStock(productId, warehouseId).add(pending);
    }
}
