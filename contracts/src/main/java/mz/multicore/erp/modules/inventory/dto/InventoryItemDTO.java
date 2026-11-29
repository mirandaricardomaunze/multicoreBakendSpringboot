package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/**
 * Representa a contagem individual de um produto numa sessão de inventário.
 * {@code expectedQuantity}, {@code difference} e {@code financialImpact} chegam vazios (null) a quem
 * conta enquanto a sessão não está fechada (SPEC-ICF §4.2).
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
        String notes
) {
    public InventoryItemDTO {
        if (countedQuantity == null) countedQuantity = BigDecimal.ZERO;
        if (unitCost == null) unitCost = BigDecimal.ZERO;
        if (difference == null && expectedQuantity != null) difference = countedQuantity.subtract(expectedQuantity);
        if (financialImpact == null && difference != null) financialImpact = difference.multiply(unitCost);
    }
}
