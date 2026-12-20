package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/** Line of a count session: item + count + (after applying) system quantity. */
public record InventoryCountLineDTO(
        Long lineId,
        Long productId,
        String sku,
        String name,
        BigDecimal countedQuantity,
        BigDecimal systemQuantity
) {
    /** Difference counted − system (only available after applying); null otherwise. */
    public BigDecimal difference() {
        if (countedQuantity == null || systemQuantity == null) return null;
        return countedQuantity.subtract(systemQuantity);
    }
}
