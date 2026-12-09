package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewLineDTO;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * The single source for what closing a physical inventory does (SPEC-ICF §5.1, §5.5): the preview shows it
 * and the close applies it, so the manager confirms exactly the numbers that will move stock.
 */
final class InventoryClosePlan {

    private final InventoryPhysicalSession session;
    private final Warehouse warehouse;
    private final List<InventoryPhysicalItem> adjustments;
    private final int countedLines;
    private final int uncountedLines;

    private InventoryClosePlan(InventoryPhysicalSession session, Warehouse warehouse,
                               List<InventoryPhysicalItem> adjustments, int countedLines, int uncountedLines) {
        this.session = session;
        this.warehouse = warehouse;
        this.adjustments = adjustments;
        this.countedLines = countedLines;
        this.uncountedLines = uncountedLines;
    }

    /** Recalculates the session and keeps only counted lines with a non-zero difference. */
    static InventoryClosePlan of(InventoryPhysicalSession session, Warehouse warehouse) {
        session.recalculateTotals();
        List<InventoryPhysicalItem> adjustments = new ArrayList<>();
        int counted = 0;
        int uncounted = 0;
        for (InventoryPhysicalItem item : session.getItems()) {
            if (!item.isCounted()) {
                uncounted++;
                continue;
            }
            counted++;
            if (item.adjustmentQuantity().signum() != 0) {
                adjustments.add(item);
            }
        }
        return new InventoryClosePlan(session, warehouse, List.copyOf(adjustments), counted, uncounted);
    }

    boolean hasCountedLines() {
        return countedLines > 0;
    }

    List<InventoryPhysicalItem> adjustments() {
        return adjustments;
    }

    Warehouse warehouse() {
        return warehouse;
    }

    InventoryClosePreviewDTO toPreview() {
        BigDecimal surplus = BigDecimal.ZERO;
        BigDecimal deficit = BigDecimal.ZERO;
        List<InventoryClosePreviewLineDTO> lines = new ArrayList<>();
        for (InventoryPhysicalItem item : adjustments) {
            BigDecimal impact = item.getFinancialImpact();
            if (impact.signum() > 0) {
                surplus = surplus.add(impact);
            } else {
                deficit = deficit.add(impact.abs());
            }
            lines.add(new InventoryClosePreviewLineDTO(item.getProduct().getId(), item.getProductCode(),
                    item.getProductName(), item.getExpectedQuantity(), item.getCountedQuantity(),
                    item.getDifference(), impact));
        }
        return new InventoryClosePreviewDTO(session.getId(), session.getInventoryNumber(),
                warehouse.getId(), warehouse.getName(), countedLines, adjustments.size(), uncountedLines,
                surplus, deficit, surplus.subtract(deficit), lines);
    }
}
