package mz.multicore.erp.modules.manufacturing.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.service.StockLookup;
import mz.multicore.erp.modules.manufacturing.model.ProductionOrder;
import mz.multicore.erp.modules.manufacturing.model.ProductionOrderLine;

import java.math.BigDecimal;

/**
 * Checks every raw material before a production order consumes anything, so a shortage never leaves it half done.
 * Compares the stock with the quantity each line is about to consume (set from the quantity produced).
 */
final class ProductionShortageCheck {

    private ProductionShortageCheck() {
    }

    static void assertAvailable(StockLookup stockLookup, ProductionOrder order) {
        if (order.getSourceWarehouse() == null) return;
        Long warehouseId = order.getSourceWarehouse().getId();
        for (ProductionOrderLine line : order.getLines()) {
            if (!line.getComponentProduct().isStockTracked()) continue;
            BigDecimal available = stockLookup.findForReservation(line.getComponentProduct().getId(), warehouseId)
                    .map(Stock::getQuantity).orElse(BigDecimal.ZERO);
            BigDecimal needed = line.getConsumedQuantity() != null && line.getConsumedQuantity().signum() > 0
                    ? line.getConsumedQuantity() : line.getPlannedQuantity();
            if (available.compareTo(needed) < 0) {
                throw new BusinessRuleException("Falta " + line.getComponentProduct().getName() + ": a ordem precisa de "
                        + DisplayNumbers.qty(needed) + " e há " + DisplayNumbers.qty(available)
                        + " em " + order.getSourceWarehouse().getName() + ".");
            }
        }
    }
}
