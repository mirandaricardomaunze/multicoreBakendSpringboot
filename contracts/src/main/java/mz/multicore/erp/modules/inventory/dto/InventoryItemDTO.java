package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/**
 * Represents the individual count of a product in an inventory session.
 * {@code expectedQuantity}, {@code difference} and {@code financialImpact} arrive empty (null) to whoever
 * is counting while the session is not closed (SPEC-ICF §4.2). {@code counted} is the "counted" mark
 * (SPEC-ICF §5.1): only marked lines are adjusted at close; a count of 0 with the mark is valid.
 */
public record InventoryItemDTO(
        Long id,
        Long productId,
        String productCode,
        String productName,
        String barcode,
        BigDecimal expectedQuantity,
        BigDecimal countedQuantity,
        BigDecimal difference,
        BigDecimal unitCost,
        BigDecimal financialImpact,
        String notes,
        boolean counted
) {
    public InventoryItemDTO {
        if (countedQuantity == null) countedQuantity = BigDecimal.ZERO;
        if (unitCost == null) unitCost = BigDecimal.ZERO;
        if (difference == null && expectedQuantity != null) difference = countedQuantity.subtract(expectedQuantity);
        if (financialImpact == null && difference != null) financialImpact = difference.multiply(unitCost);
    }
}
