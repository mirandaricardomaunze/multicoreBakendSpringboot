package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;

import java.math.BigDecimal;

/** How a recorded count becomes the line's counted quantity (SPEC-ICF §5.1, §5.3). */
final class InventoryCountRules {

    private InventoryCountRules() {
    }

    /** Setting fixes the count; incrementing (barcode scan) adds to the count already made. */
    static BigDecimal newCount(InventoryPhysicalItem item, UpdateInventoryItemCountRequest request) {
        BigDecimal quantity = request.countedQuantity() != null ? request.countedQuantity() : BigDecimal.ZERO;
        if (request.incrementMode()) {
            BigDecimal current = item.isCounted() ? item.getCountedQuantity() : BigDecimal.ZERO;
            quantity = current.add(quantity.compareTo(BigDecimal.ZERO) > 0 ? quantity : BigDecimal.ONE);
        }
        if (quantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("A quantidade contada não pode ser negativa.");
        }
        return quantity;
    }
}
