package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The expected quantity shown on a line (SPEC-ICF §5.3): once counted, the one fixed at count time; before
 * that, the warehouse stock right now (informative). Closed or cancelled sessions show what was saved.
 */
@Component
class InventoryShownExpected {

    private final StockRepository stockRepository;

    InventoryShownExpected(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    Function<InventoryPhysicalItem, BigDecimal> forSession(InventoryPhysicalSession session) {
        Warehouse warehouse = session.getWarehouse();
        boolean open = session.getStatus() == InventoryStatus.DRAFT || session.getStatus() == InventoryStatus.IN_PROGRESS;
        if (warehouse == null || !open) {
            return InventoryPhysicalItem::getExpectedQuantity;
        }
        Map<Long, BigDecimal> stockNow = stockRepository.findByWarehouseId(warehouse.getId()).stream()
                .filter(s -> s.getQuantity() != null)
                .collect(Collectors.toMap(s -> s.getProduct().getId(), Stock::getQuantity, BigDecimal::add));
        return item -> item.isCounted()
                ? item.getExpectedQuantity()
                : stockNow.getOrDefault(item.getProduct().getId(), BigDecimal.ZERO);
    }
}
