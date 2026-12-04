package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cost pieces of a production order that do not depend on the stock moved. */
final class ProductionCosts {

    private ProductionCosts() {
    }

    /** Labour and overhead are per BOM base quantity: scaled like the estimate does (and productionplan). */
    static BigDecimal laborAndOverhead(ProductionOrder order) {
        if (order.getBom() == null || order.getBom().getBaseQuantity().signum() <= 0) return BigDecimal.ZERO;
        return order.getBom().getEstimatedLaborCost().add(order.getBom().getEstimatedOverheadCost())
                .multiply(order.getPlannedQuantity().divide(order.getBom().getBaseQuantity(), 6, RoundingMode.HALF_UP));
    }
}
