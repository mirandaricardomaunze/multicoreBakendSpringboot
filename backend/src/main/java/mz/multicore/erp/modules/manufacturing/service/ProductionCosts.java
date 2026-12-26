package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cost pieces of a production order that do not depend on the stock moved. */
final class ProductionCosts {

    private ProductionCosts() {
    }

    /**
     * Labour and overhead are per BOM base quantity, scaled by the quantity actually produced, as the materials and the
     * production plan are: producing less than planned does not load the unused labour onto fewer units.
     */
    static BigDecimal laborAndOverhead(ProductionOrder order, BigDecimal produced) {
        if (order.getBom() == null || order.getBom().getBaseQuantity().signum() <= 0) return BigDecimal.ZERO;
        return order.getBom().getEstimatedLaborCost().add(order.getBom().getEstimatedOverheadCost())
                .multiply(produced.divide(order.getBom().getBaseQuantity(), 6, RoundingMode.HALF_UP));
    }
}
