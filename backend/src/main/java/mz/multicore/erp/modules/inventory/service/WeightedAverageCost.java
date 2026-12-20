package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Weighted average cost: the stock the company already holds (every warehouse) at the old cost, plus the new
 * quantity at its real unit cost. The product cost drives the cost of goods sold, wastes and adjustments, so a
 * purchase at a new price must move it. Call it <b>before</b> the entry movement, while the stock on hand still
 * excludes the new quantity. A product never costed (cost zero) or with no stock takes the new cost as it is.
 */
public final class WeightedAverageCost {

    /** The average is kept with 4 decimals (V181): rounding it to the cent at every purchase drifted cheap items. */
    public static final int SCALE = 4;

    private WeightedAverageCost() {
    }

    public static void apply(StockRepository stockRepository, Product product, Warehouse warehouse,
                             BigDecimal quantity, BigDecimal unitCost) {
        if (unitCost == null || unitCost.signum() < 0 || quantity == null || quantity.signum() <= 0 || product.getId() == null) return;
        BigDecimal onHand = companyOnHand(stockRepository, product, warehouse);
        BigDecimal oldCost = product.getPurchasePrice() == null ? BigDecimal.ZERO : product.getPurchasePrice();
        if (onHand.signum() == 0 || oldCost.signum() == 0) {
            product.setPurchasePrice(unitCost.setScale(SCALE, RoundingMode.HALF_UP));
            return;
        }
        product.setPurchasePrice(onHand.multiply(oldCost).add(unitCost.multiply(quantity))
                .divide(onHand.add(quantity), SCALE, RoundingMode.HALF_UP));
    }

    /**
     * Return to the supplier: the quantity leaves at the cost it came in, so the stock that stays keeps its value
     * ({@code (onHand x average - quantity x unitCost) / (onHand - quantity)}). Call it <b>before</b> the exit movement.
     * Returning everything, or a product never costed, leaves the cost as it is.
     */
    public static void applyReturn(StockRepository stockRepository, Product product, Warehouse warehouse,
                                   BigDecimal quantity, BigDecimal unitCost) {
        if (unitCost == null || unitCost.signum() < 0 || quantity == null || quantity.signum() <= 0 || product.getId() == null) return;
        BigDecimal onHand = companyOnHand(stockRepository, product, warehouse);
        BigDecimal oldCost = product.getPurchasePrice() == null ? BigDecimal.ZERO : product.getPurchasePrice();
        BigDecimal remaining = onHand.subtract(quantity);
        if (remaining.signum() <= 0 || oldCost.signum() == 0) return;
        product.setPurchasePrice(onHand.multiply(oldCost).subtract(quantity.multiply(unitCost))
                .divide(remaining, SCALE, RoundingMode.HALF_UP).max(BigDecimal.ZERO));
    }

    /**
     * Cost added to stock that already exists, without a quantity inflow (import costs,
     * MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC §4.4): the company's stock value rises by {@code addedCost} and the average becomes
     * {@code (stock × average + cost) / stock}, 4 decimal places HALF_UP. With no stock or no cost, nothing changes.
     */
    public static void absorb(StockRepository stockRepository, Product product, Warehouse warehouse,
                              BigDecimal addedCost) {
        BigDecimal oldCost = product.getPurchasePrice() == null ? BigDecimal.ZERO : product.getPurchasePrice();
        BigDecimal newCost = absorbedCost(stockRepository, product, warehouse, oldCost, addedCost);
        if (newCost != oldCost) product.setPurchasePrice(newCost);
    }

    /**
     * The average that {@link #absorb} would give from {@code currentCost}, without changing the item (preview of the
     * import costs). With no stock or no cost it returns {@code currentCost} as given.
     */
    public static BigDecimal absorbedCost(StockRepository stockRepository, Product product, Warehouse warehouse,
                                          BigDecimal currentCost, BigDecimal addedCost) {
        if (addedCost == null || addedCost.signum() <= 0 || product.getId() == null) return currentCost;
        BigDecimal onHand = companyOnHand(stockRepository, product, warehouse);
        if (onHand.signum() == 0) return currentCost;
        return onHand.multiply(currentCost).add(addedCost).divide(onHand, SCALE, RoundingMode.HALF_UP);
    }

    /** Stock of the item across all warehouses of the company of the given warehouse (never negative). */
    private static BigDecimal companyOnHand(StockRepository stockRepository, Product product, Warehouse warehouse) {
        Long companyId = warehouse == null || warehouse.getCompany() == null ? null : warehouse.getCompany().getId();
        return stockRepository.findByProductId(product.getId()).stream()
                .filter(stock -> companyId == null || (stock.getWarehouse() != null && stock.getWarehouse().getCompany() != null
                        && companyId.equals(stock.getWarehouse().getCompany().getId())))
                .map(Stock::getQuantity).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(companyId == null ? BigDecimal.ZERO : inTransit(stockRepository, product.getId(), companyId))
                .max(BigDecimal.ZERO);
    }

    /** Goods on the road between warehouses still belong to the company and carry the old cost. */
    private static BigDecimal inTransit(StockRepository stockRepository, Long productId, Long companyId) {
        BigDecimal quantity = stockRepository.sumInTransitQuantity(productId, companyId);
        return quantity == null ? BigDecimal.ZERO : quantity;
    }
}
