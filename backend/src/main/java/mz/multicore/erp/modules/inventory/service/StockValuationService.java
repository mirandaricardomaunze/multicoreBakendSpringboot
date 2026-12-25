package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.inventory.dto.StockValuationDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Value of the stock the company holds, per product, at the product cost (weighted average). */
@Service
public class StockValuationService {

    private final StockRepository stockRepository;

    public StockValuationService(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> valueByProduct(Long companyId) {
        CurrentUserContext.requireCompany(companyId);
        Map<Long, BigDecimal> values = new HashMap<>();
        Map<Long, BigDecimal> costs = new HashMap<>();
        for (Stock stock : stockRepository.findByWarehouseCompanyId(companyId)) {
            BigDecimal qty = stock.getQuantity() == null ? BigDecimal.ZERO : stock.getQuantity();
            BigDecimal cost = stock.getProduct().getPurchasePrice() == null ? BigDecimal.ZERO : stock.getProduct().getPurchasePrice();
            if (cost.signum() <= 0 || !stock.getProduct().isStockTracked()) continue;
            costs.putIfAbsent(stock.getProduct().getId(), cost); // also for goods held only in transit
            if (qty.signum() <= 0) continue;
            values.merge(stock.getProduct().getId(), qty.multiply(cost), BigDecimal::add);
        }
        // Dispatched and not yet received: out of the origin warehouse, still the company's stock.
        for (Object[] row : stockRepository.inTransitQuantitiesByProduct(companyId)) {
            BigDecimal cost = costs.get((Long) row[0]);
            BigDecimal qty = (BigDecimal) row[1];
            if (cost != null && qty != null && qty.signum() > 0) values.merge((Long) row[0], qty.multiply(cost), BigDecimal::add);
        }
        return values;
    }

    /** Total at cost for the warehouses screen. Cost reveals margins, so only a manager or an administrator sees it. */
    @Transactional(readOnly = true)
    public StockValuationDTO summary(Long companyId) {
        PermissionGuard.requireManagerOrAdmin("ver o valor do stock ao custo");
        return new StockValuationDTO(valueByProduct(companyId).values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
