package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.OrderStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.inventory.model.Warehouse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure rules for changing an order that is already in picking or picked. No IO.
 *
 * <p>What counts as "already with the warehouse" depends on the status: for a picked order it is the verified
 * quantity; for an order in picking there is no verification yet, so the warehouse is working
 * from the printed sheet - the ordered quantity. The difference against the new lines, item by item,
 * is what is still to be fetched ({@code toPick}) or what must go back on the shelf ({@code toReturn}).
 */
final class OrderSeparationAmendment {

    record Change(Product product, BigDecimal toPick, BigDecimal toReturn) {}

    private final Map<Long, BigDecimal> orderedByProduct;
    private final Map<Long, BigDecimal> baselineByProduct;
    private final Map<Long, BigDecimal> separatedByProduct;
    private final Map<Long, Product> products;

    private OrderSeparationAmendment(Map<Long, BigDecimal> orderedByProduct,
                                     Map<Long, BigDecimal> baselineByProduct,
                                     Map<Long, BigDecimal> separatedByProduct,
                                     Map<Long, Product> products) {
        this.orderedByProduct = orderedByProduct;
        this.baselineByProduct = baselineByProduct;
        this.separatedByProduct = separatedByProduct;
        this.products = products;
    }

    /** Snapshot of the lines before they are replaced. The warehouse of a picking in progress does not change. */
    static OrderSeparationAmendment snapshot(Order order, Warehouse target) {
        if (!target.getId().equals(order.getWarehouse().getId())) {
            throw new BusinessRuleException("A encomenda " + order.getOrderNumber() + " já está a ser separada no armazém "
                    + order.getWarehouse().getName() + ": o armazém não pode ser trocado. Cancele e crie uma nova encomenda.");
        }
        return snapshot(order);
    }

    static OrderSeparationAmendment snapshot(Order order) {
        boolean separated = OrderStatus.is(order.getStatus(), OrderStatus.SEPARATED);
        Map<Long, BigDecimal> ordered = new HashMap<>();
        Map<Long, BigDecimal> baseline = new LinkedHashMap<>();
        Map<Long, BigDecimal> picked = new HashMap<>();
        Map<Long, Product> products = new LinkedHashMap<>();
        for (OrderLine line : order.getLines()) {
            Long productId = line.getProduct().getId();
            BigDecimal separatedQty = nz(line.getSeparatedQuantity());
            ordered.merge(productId, nz(line.getQuantity()), BigDecimal::add);
            baseline.merge(productId, separated ? separatedQty : nz(line.getQuantity()), BigDecimal::add);
            picked.merge(productId, separatedQty, BigDecimal::add);
            products.putIfAbsent(productId, line.getProduct());
        }
        return new OrderSeparationAmendment(ordered, baseline, picked, products);
    }

    /**
     * Difference per item, in the order of the old lines and then the new ones. Only counts an item whose
     * ordered quantity changed: the shortfall of an already verified partial picking does not go back to the warehouse
     * just because the remarks were corrected.
     */
    List<Change> changesFor(List<OrderLine> replacement) {
        Map<Long, BigDecimal> requested = new LinkedHashMap<>();
        Map<Long, Product> all = new LinkedHashMap<>(products);
        for (OrderLine line : replacement) {
            Long productId = line.getProduct().getId();
            requested.merge(productId, nz(line.getQuantity()), BigDecimal::add);
            all.putIfAbsent(productId, line.getProduct());
        }
        List<Change> changes = new ArrayList<>();
        for (var entry : all.entrySet()) {
            BigDecimal wanted = requested.getOrDefault(entry.getKey(), BigDecimal.ZERO);
            if (wanted.compareTo(orderedByProduct.getOrDefault(entry.getKey(), BigDecimal.ZERO)) == 0) continue;
            BigDecimal delta = wanted.subtract(baselineByProduct.getOrDefault(entry.getKey(), BigDecimal.ZERO));
            if (delta.signum() > 0) {
                changes.add(new Change(entry.getValue(), delta, BigDecimal.ZERO));
            } else if (delta.signum() < 0) {
                changes.add(new Change(entry.getValue(), BigDecimal.ZERO, delta.negate()));
            }
        }
        return changes;
    }

    /**
     * Calculates the difference, carries what was already verified over to the new lines and, if there is new work for the
     * warehouse (pick what is missing, return what is left over), puts the order back into picking.
     */
    List<Change> applyTo(Order order, List<OrderLine> replacement) {
        List<Change> changes = changesFor(replacement);
        carrySeparated(replacement);
        if (!changes.isEmpty()) order.setStatus(OrderStatus.IN_SEPARATION.name());
        return changes;
    }

    /**
     * What was already verified remains verified on the new lines of the same item, up to the quantity
     * of each line. The next verification again states how much left for each one.
     */
    void carrySeparated(List<OrderLine> replacement) {
        Map<Long, BigDecimal> remaining = new HashMap<>(separatedByProduct);
        for (OrderLine line : replacement) {
            Long productId = line.getProduct().getId();
            BigDecimal available = remaining.getOrDefault(productId, BigDecimal.ZERO);
            BigDecimal carried = available.min(nz(line.getQuantity())).max(BigDecimal.ZERO);
            line.setSeparatedQuantity(carried);
            remaining.put(productId, available.subtract(carried));
        }
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
