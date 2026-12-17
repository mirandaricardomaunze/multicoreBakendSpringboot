package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.repository.OrderLineRepository;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.InventoryService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

/**
 * Stock-out for a sale that does not come from an order: direct invoice, converted quotation,
 * invoice approved after a special discount, and POS.
 *
 * <p>Before recording the stock-out, it confirms that it does not take stock reserved for picking requests
 * (the same rule as order invoicing, in {@link OrderStockAvailability}). Without this the counter
 * sold what the warehouse had already picked for another customer.
 */
@Component
public class SaleStockIssuer {

    private final InventoryService inventoryService;
    private final OrderLineRepository orderLineRepository;

    public SaleStockIssuer(@Lazy InventoryService inventoryService, OrderLineRepository orderLineRepository) {
        this.inventoryService = inventoryService;
        this.orderLineRepository = orderLineRepository;
    }

    /** Checks the free stock of all lines and only then records the stock-out of each one. */
    public void issue(Invoice invoice, Warehouse warehouse, String description) {
        OrderStockAvailability.require(null, warehouse, invoice.getLines().stream()
                .map(line -> new OrderStockAvailability.Outgoing(line.getProduct(), line.getQuantity())).toList(),
                inventoryService, orderLineRepository);
        for (InvoiceLine line : invoice.getLines()) {
            inventoryService.registerMovement(line.getProduct(), warehouse, line.getQuantity().negate(),
                    "SALE", line.getBatchNumber(), line.getSerialNumber(), description);
        }
    }
}
