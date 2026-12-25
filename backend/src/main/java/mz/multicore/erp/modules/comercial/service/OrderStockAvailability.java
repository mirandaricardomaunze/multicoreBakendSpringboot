package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.repository.OrderLineRepository;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.service.InventoryService;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Before an order's goods leave, confirms that stock promised to another request does not leave.
 *
 * <p>Available = physical (with the stock row locked) - active reservations in the warehouse + the order's own
 * reservation, which is the one that will consume it. Without this, an A4 order (which does not reserve)
 * took stock already picked for a picking request, and the warehouse only found out at verification.
 */
final class OrderStockAvailability {

    /** Uma saída de stock: o artigo e a quantidade. */
    record Outgoing(Product product, BigDecimal quantity) {}

    private OrderStockAvailability() {
    }

    /** @param order source order, or {@code null} when the stock-out does not come from one (standalone guide) */
    static void require(Order order, Warehouse warehouse, List<Outgoing> outgoing,
                        InventoryService inventoryService, OrderLineRepository orderLineRepository) {
        Map<Long, BigDecimal> ownReservation = new HashMap<>();
        if (order != null && order.isReservationActive() && order.getWarehouse() != null
                && order.getWarehouse().getId().equals(warehouse.getId())) {
            for (OrderLine line : order.getLines()) {
                ownReservation.merge(line.getProduct().getId(), zeroIfNull(line.getReservedQuantity()), BigDecimal::add);
            }
        }
        Map<Long, BigDecimal> needed = new LinkedHashMap<>();
        Map<Long, Product> products = new HashMap<>();
        for (Outgoing item : outgoing) {
            // Services and other untracked products never hold stock, matching registerMovement, which skips them.
            if (!item.product().isStockTracked()) continue;
            needed.merge(item.product().getId(), item.quantity(), BigDecimal::add);
            products.put(item.product().getId(), item.product());
        }
        for (Map.Entry<Long, BigDecimal> entry : needed.entrySet()) {
            Long productId = entry.getKey();
            BigDecimal physical = zeroIfNull(inventoryService.lockAndGetPhysicalQuantity(productId, warehouse.getId()));
            BigDecimal reserved = zeroIfNull(orderLineRepository.sumActiveReservations(productId, warehouse.getId()));
            BigDecimal available = physical.subtract(reserved).add(ownReservation.getOrDefault(productId, BigDecimal.ZERO));
            if (available.compareTo(entry.getValue()) < 0) {
                // The reservation sentence only when other orders really hold part of the stock.
                BigDecimal heldByOthers = reserved.subtract(ownReservation.getOrDefault(productId, BigDecimal.ZERO));
                String reservedNote = heldByOthers.signum() > 0
                        ? " (" + DisplayNumbers.qty(heldByOthers) + " reservado para pedidos de separação)." : ".";
                throw new InsufficientStockException("Stock disponível insuficiente para " + products.get(productId).getName()
                        + " no armazém " + warehouse.getName() + ": precisa de " + DisplayNumbers.qty(entry.getValue())
                        + ", livre " + DisplayNumbers.qty(available.max(BigDecimal.ZERO)) + reservedNote);
            }
        }
    }

    /**
     * Confirms the free stock of all lines in the order's warehouse (summed per item) and reserves it:
     * each line gets its reserved quantity and the active reservation. Picking requests and API orders.
     */
    static void requireAndReserve(Order order, InventoryService inventoryService, OrderLineRepository orderLineRepository) {
        require(order, order.getWarehouse(), order.getLines().stream()
                .map(l -> new Outgoing(l.getProduct(), l.getQuantity())).toList(), inventoryService, orderLineRepository);
        order.getLines().forEach(line -> line.setReservedQuantity(line.getQuantity()));
        order.setReservationActive(true);
    }

    private static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
