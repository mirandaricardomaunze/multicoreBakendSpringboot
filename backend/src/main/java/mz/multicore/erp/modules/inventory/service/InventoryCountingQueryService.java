package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Provides tenant-scoped physical inventory queries and DTO projections. */
@Component
public class InventoryCountingQueryService {

    private final InventoryPhysicalSessionRepository sessionRepository;
    private final StockRepository stockRepository;

    public InventoryCountingQueryService(InventoryPhysicalSessionRepository sessionRepository,
                                         StockRepository stockRepository) {
        this.sessionRepository = sessionRepository;
        this.stockRepository = stockRepository;
    }

    public InventoryPhysicalSession getSessionEntity(Long id, Long companyId) {
        return sessionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new BusinessRuleException("Sessão de inventário não encontrada."));
    }

    public InventoryPhysicalSession getSessionEntityForUpdate(Long id, Long companyId) {
        return sessionRepository.findForUpdateByIdAndCompanyId(id, companyId)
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

    public BigDecimal calculateStockInWarehouse(Long productId, Long warehouseId) {
        return stockRepository.findByProductIdAndWarehouseId(productId, warehouseId)
                .map(Stock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    public BigDecimal calculateStockInWarehouseForUpdate(Long productId, Long warehouseId) {
        return stockRepository.findForReservation(productId, warehouseId)
                .map(Stock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    public InventorySessionDTO toDTO(InventoryPhysicalSession session, boolean summaryOnly) {
        boolean blind = session.isBlindCounting() && session.getStatus() != InventoryStatus.CLOSED;
        List<InventoryItemDTO> itemDTOs = summaryOnly ? List.of() : session.getItems().stream()
                .map(item -> new InventoryItemDTO(
                        item.getId(), item.getProduct().getId(), item.getProductCode(),
                        item.getProductName(), item.getBarcode(), blind ? BigDecimal.ZERO : item.getExpectedQuantity(),
                        item.getCountedQuantity(), blind || !item.isCounted() ? BigDecimal.ZERO : item.getDifference(), item.getUnitCost(),
                        blind || !item.isCounted() ? BigDecimal.ZERO : item.getFinancialImpact(), item.getNotes()
                ))
                .toList();

        return new InventorySessionDTO(
                session.getId(), session.getInventoryNumber(), session.getDescription(),
                session.getStatus(), session.isBlindCounting(), session.getStartDate(),
                session.getEndDate(), session.getCompanyId(), session.getTotalItems(),
                session.getItemsCounted(), blind ? BigDecimal.ZERO : session.getTotalSurplusValue(),
                blind ? BigDecimal.ZERO : session.getTotalDeficitValue(),
                blind ? BigDecimal.ZERO : session.getNetFinancialImpact(),
                itemDTOs, session.getNotes(), session.getWarehouseId()
        );
    }
}
