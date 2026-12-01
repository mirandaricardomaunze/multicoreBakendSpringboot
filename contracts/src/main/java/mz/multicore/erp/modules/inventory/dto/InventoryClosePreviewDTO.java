package mz.multicore.erp.modules.inventory.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * What "Fecho &amp; Acerto" will do, computed with the same rules as the close itself (SPEC-ICF §5.5).
 *
 * @param countedLines   lines with the counted mark
 * @param adjustLines    counted lines whose difference is not zero (the ones that move stock)
 * @param uncountedLines lines nobody counted; they will not be changed
 * @param surplusValue   sum of positive financial impacts
 * @param deficitValue   sum of negative financial impacts, as a positive amount
 * @param netValue       surplus minus deficit
 * @param lines          the lines that will be adjusted
 */
public record InventoryClosePreviewDTO(
        Long sessionId,
        String inventoryNumber,
        Long warehouseId,
        String warehouseName,
        int countedLines,
        int adjustLines,
        int uncountedLines,
        BigDecimal surplusValue,
        BigDecimal deficitValue,
        BigDecimal netValue,
        List<InventoryClosePreviewLineDTO> lines
) {
    public InventoryClosePreviewDTO {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
