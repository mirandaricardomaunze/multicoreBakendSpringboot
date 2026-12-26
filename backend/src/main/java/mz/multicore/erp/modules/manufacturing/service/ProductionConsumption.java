package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;
import mz.multicore.erp.modules.manufacturing.model.ProductionOrderLine;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** How much of each raw material a completion consumes. */
final class ProductionConsumption {

    private ProductionConsumption() {
    }

    /** Decision 2026-12-03: materials follow what was produced; waste is recorded apart, as a write-off. */
    static void scaleToProduced(ProductionOrder order, BigDecimal produced) {
        for (ProductionOrderLine line : order.getLines()) {
            line.setConsumedQuantity(produced.compareTo(order.getPlannedQuantity()) == 0 ? line.getPlannedQuantity()
                    : line.getPlannedQuantity().multiply(produced).divide(order.getPlannedQuantity(), 4, RoundingMode.HALF_UP));
        }
    }
}
