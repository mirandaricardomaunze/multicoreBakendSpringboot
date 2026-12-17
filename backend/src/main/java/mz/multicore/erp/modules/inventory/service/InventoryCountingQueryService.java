package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/** Tenant-scoped queries, expected stock and DTO projection (with the profile-based visibility rule) for physical inventory. */
@Component
public class InventoryCountingQueryService {

    private final InventoryPhysicalSessionRepository sessionRepository;
    private final StockRepository stockRepository;
    private final InventoryShownExpected shownExpected;

    public InventoryCountingQueryService(InventoryPhysicalSessionRepository sessionRepository,
                                         StockRepository stockRepository, InventoryShownExpected shownExpected) {
        this.sessionRepository = sessionRepository;
        this.stockRepository = stockRepository;
        this.shownExpected = shownExpected;
    }

    public InventoryPhysicalSession getSessionEntity(Long id, Long companyId) {
        return sessionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new BusinessRuleException("Sessão de inventário não encontrada."));
    }

    public InventorySessionDTO getSessionById(Long sessionId, Long companyId) {
        return toDTO(getSessionEntity(sessionId, companyId), false);
    }

    public List<InventorySessionDTO> listSessions(Long companyId) {
        return sessionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(s -> toDTO(s, true))
                .toList();
    }

    public BigDecimal calculateTotalStock(Long productId) {
        return stockRepository.findByProductId(productId).stream().map(Stock::getQuantity)
                .filter(q -> q != null).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Stock of one item in a single warehouse: the expected quantity of a physical count (SPEC-ICF §5.2). */
    public BigDecimal warehouseStock(Long productId, Long warehouseId) {
        return stockRepository.findByProductIdAndWarehouseId(productId, warehouseId)
                .map(Stock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    public InventorySessionDTO toDTO(InventoryPhysicalSession session, boolean summaryOnly) {
        Function<InventoryPhysicalItem, BigDecimal> expected = summaryOnly ? null : shownExpected.forSession(session);
        List<InventoryItemDTO> itemDTOs = summaryOnly ? List.of() : session.getItems().stream()
                .map(item -> new InventoryItemDTO(
                        item.getId(), item.getProduct().getId(), item.getProductCode(),
                        item.getProductName(), item.getBarcode(), expected.apply(item),
                        item.getCountedQuantity(), item.getDifference(), item.getUnitCost(),
                        item.getFinancialImpact(), item.getNotes(), item.isCounted()
                ))
                .toList();

        Warehouse warehouse = session.getWarehouse();
        InventorySessionDTO dto = new InventorySessionDTO(
                session.getId(), session.getInventoryNumber(), session.getDescription(),
                session.getStatus(), false, session.getStartDate(),
                session.getEndDate(), session.getCompanyId(), session.getTotalItems(),
                session.getItemsCounted(), session.getTotalSurplusValue(),
                session.getTotalDeficitValue(), session.getNetFinancialImpact(),
                itemDTOs, session.getNotes(),
                warehouse != null ? warehouse.getId() : null,
                warehouse != null ? warehouse.getName() : null
        );
        return InventoryCountingVisibility.showsSystemFigures(session.getStatus())
                ? dto : InventoryCountingVisibility.hideSystemFigures(dto);
    }
}
