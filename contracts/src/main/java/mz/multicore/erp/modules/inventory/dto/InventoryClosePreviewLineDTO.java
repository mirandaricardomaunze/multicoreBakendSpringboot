package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;

/** One line that "Fecho &amp; Acerto" will adjust (SPEC-ICF §5.5). */
public record InventoryClosePreviewLineDTO(
        Long productId,
        String productCode,
        String productName,
        BigDecimal expectedQuantity,
        BigDecimal countedQuantity,
        BigDecimal difference,
        BigDecimal financialImpact
) {
}
