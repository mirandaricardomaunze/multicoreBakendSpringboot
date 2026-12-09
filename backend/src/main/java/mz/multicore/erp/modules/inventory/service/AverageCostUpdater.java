package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductCommandService;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Weighted average cost of a product made in-house (carcass cuts, bakery production): the stock already in the
 * warehouse at the old cost plus the new quantity at its real cost. Call it <b>before</b> the entry movement, so
 * the stock on hand still excludes the new quantity.
 */
@Component
public class AverageCostUpdater {

    /** Scale of every unit cost derived from the weighted average (4 decimals, V181). */
    public static final int COST_SCALE = WeightedAverageCost.SCALE;

    private final StockRepository stockRepository;
    private final ProductCommandService productCommands;

    public AverageCostUpdater(StockRepository stockRepository, ProductCommandService productCommands) {
        this.stockRepository = stockRepository;
        this.productCommands = productCommands;
    }

    public void beforeEntry(Product product, Warehouse warehouse, BigDecimal quantity, BigDecimal totalCost) {
        if (quantity == null || quantity.signum() <= 0 || totalCost == null) return;
        WeightedAverageCost.apply(stockRepository, product, warehouse, quantity,
                totalCost.divide(quantity, 6, RoundingMode.HALF_UP));
        productCommands.saveProduct(product);
    }

    /** Return to the supplier: call before the exit movement; the goods leave at the cost they came in with. */
    public void beforeReturn(Product product, Warehouse warehouse, BigDecimal quantity, BigDecimal unitCost) {
        if (quantity == null || quantity.signum() <= 0 || unitCost == null) return;
        WeightedAverageCost.applyReturn(stockRepository, product, warehouse, quantity, unitCost);
        productCommands.saveProduct(product);
    }

    /**
     * Sobe o custo médio com um custo acrescentado ao stock que já existe, sem entrada de quantidade (custos de
     * importação, MOEDA_ESTRANGEIRA_IMPORTACAO_SPEC §4.4).
     */
    public void absorbCost(Product product, Warehouse warehouse, BigDecimal addedCost) {
        if (addedCost == null || addedCost.signum() <= 0) return;
        WeightedAverageCost.absorb(stockRepository, product, warehouse, addedCost);
        productCommands.saveProduct(product);
    }

    /** O médio que {@link #absorbCost} daria a partir de {@code currentCost}, sem gravar nada (pré-visualização). */
    public BigDecimal costAfterAbsorbing(Product product, Warehouse warehouse, BigDecimal currentCost,
                                         BigDecimal addedCost) {
        return WeightedAverageCost.absorbedCost(stockRepository, product, warehouse, currentCost, addedCost);
    }
}
