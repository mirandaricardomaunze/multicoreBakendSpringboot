package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Consultas tenant-scoped, stock esperado e projecção DTO (com a regra de visibilidade por perfil) de inventário físico. */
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

    public InventorySessionDTO getSessionById(Long sessionId, Long companyId) {
        return toDTO(getSessionEntity(sessionId, companyId), false);
    }

    public List<InventorySessionDTO> listSessions(Long companyId) {
        return sessionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(s -> toDTO(s, true))
                .toList();
    }

    public BigDecimal calculateTotalStock(Long productId) {
        List<Stock> stocks = stockRepository.findByProductId(productId);
        BigDecimal total = BigDecimal.ZERO;
        for (Stock s : stocks) {
            if (s.getQuantity() != null) {
                total = total.add(s.getQuantity());
            }
        }
        return total;
    }

    /** Stock de um artigo num só armazém: o esperado de uma contagem física (SPEC-ICF §5.2). */
    public BigDecimal warehouseStock(Long productId, Long warehouseId) {
        return stockRepository.findByProductIdAndWarehouseId(productId, warehouseId)
                .map(Stock::getQuantity)
                .orElse(BigDecimal.ZERO);
    }

    /**
     * Esperado mostrado de uma linha: o fixado na contagem; antes de contada, o stock actual do armazém
     * (informativo, SPEC-ICF §5.3). Sessões fechadas mostram o que ficou gravado.
     */
    private Function<InventoryPhysicalItem, BigDecimal> shownExpected(InventoryPhysicalSession session) {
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

    public InventorySessionDTO toDTO(InventoryPhysicalSession session, boolean summaryOnly) {
        Function<InventoryPhysicalItem, BigDecimal> expected = summaryOnly ? null : shownExpected(session);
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
