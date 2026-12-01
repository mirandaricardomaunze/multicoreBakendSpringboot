package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalItemRepository;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Ciclo de vida das sessões de contagem física e ajustes de stock resultantes. */
@Component
public class InventoryCountingLifecycleService {

    private final InventoryPhysicalSessionRepository sessionRepository;
    private final InventoryPhysicalItemRepository itemRepository;
    private final ProductLookup productLookup;
    private final InventoryCountingWarehouseGuard warehouseGuard;
    private final InventoryService inventoryService;
    private final InventoryCountingQueryService queryService;

    public InventoryCountingLifecycleService(InventoryPhysicalSessionRepository sessionRepository,
                                             InventoryPhysicalItemRepository itemRepository,
                                             ProductLookup productLookup,
                                             InventoryCountingWarehouseGuard warehouseGuard,
                                             InventoryService inventoryService,
                                             InventoryCountingQueryService queryService) {
        this.sessionRepository = sessionRepository;
        this.itemRepository = itemRepository;
        this.productLookup = productLookup;
        this.warehouseGuard = warehouseGuard;
        this.inventoryService = inventoryService;
        this.queryService = queryService;
    }

    public InventorySessionDTO createSession(CreateInventorySessionRequest request, Long companyId) {
        Warehouse warehouse = warehouseGuard.warehouseForNewSession(request.warehouseId(), companyId);

        long count = sessionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).size() + 1;
        String invNumber = String.format("INV-%d/%03d", LocalDateTime.now().getYear(), count);

        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setInventoryNumber(invNumber);
        session.setDescription(request.description() != null && !request.description().isBlank()
                ? request.description().trim()
                : "Inventário Físico de Stock");
        session.setStatus(InventoryStatus.DRAFT);
        session.setStartDate(LocalDateTime.now());
        session.setCompanyId(companyId);
        session.setWarehouse(warehouse);

        List<Product> products = productLookup.listForCompany(companyId).stream()
                .filter(Product::isStockTracked)
                .toList();

        if (request.categoryFilter() != null && !request.categoryFilter().isBlank()) {
            String cat = request.categoryFilter().trim().toLowerCase();
            products = products.stream()
                    .filter(p -> p.getCategory() != null && p.getCategory().getName() != null
                            && p.getCategory().getName().toLowerCase().contains(cat))
                    .toList();
        }

        if (products.isEmpty()) {
            throw new BusinessRuleException("Nenhum produto activo com controlo de stock encontrado para o filtro seleccionado.");
        }

        for (Product product : products) {
            InventoryPhysicalItem item = new InventoryPhysicalItem();
            item.setSession(session);
            item.setProduct(product);
            item.setProductCode(product.getSku());
            item.setProductName(product.getName());
            item.setBarcode(product.getBarcode());
            item.setExpectedQuantity(queryService.warehouseStock(product.getId(), warehouse.getId()));
            item.setCountedQuantity(BigDecimal.ZERO);
            item.setUnitCost(product.getPurchasePrice() != null ? product.getPurchasePrice() : BigDecimal.ZERO);
            item.recalculate();
            session.getItems().add(item);
        }

        session.recalculateTotals();
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO startCounting(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntity(sessionId, companyId);
        if (session.getStatus() != InventoryStatus.DRAFT) {
            throw new BusinessRuleException("Apenas inventários em estado de Rascunho podem ser iniciados.");
        }
        session.setStatus(InventoryStatus.IN_PROGRESS);
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO recordCount(Long sessionId, UpdateInventoryItemCountRequest request, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntity(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED || session.getStatus() == InventoryStatus.CANCELLED) {
            throw new BusinessRuleException("Não é possível alterar a contagem de uma sessão já encerrada ou cancelada.");
        }

        InventoryPhysicalItem item = null;
        if (request.itemId() != null) {
            item = itemRepository.findById(request.itemId()).orElse(null);
        } else if (request.barcode() != null && !request.barcode().isBlank()) {
            item = itemRepository.findBySessionIdAndBarcode(sessionId, request.barcode().trim()).orElse(null);
        }
        if (item == null) {
            throw new BusinessRuleException("Item de inventário não encontrado para actualização.");
        }

        if (request.notes() != null) {
            item.setNotes(request.notes().trim());
        }
        if (request.countedQuantity() != null || request.incrementMode()) {
            fixExpectedAtCountTime(session, item, request);
            item.markCounted(newCount(item, request), CurrentUserContext.getUsername(), LocalDateTime.now());
        }
        itemRepository.save(item);

        session.recalculateTotals();
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    /**
     * Esperado na hora da contagem (SPEC-ICF §5.3): definir fixa-o no stock actual do armazém; incrementar
     * fixa-o só na primeira leitura. Sessões antigas sem armazém mantêm o esperado da abertura.
     */
    private void fixExpectedAtCountTime(InventoryPhysicalSession session, InventoryPhysicalItem item,
                                        UpdateInventoryItemCountRequest request) {
        if (session.getWarehouse() == null || (request.incrementMode() && item.isCounted())) {
            return;
        }
        item.setExpectedQuantity(queryService.warehouseStock(item.getProduct().getId(), session.getWarehouse().getId()));
    }

    /** Definir fixa o contado; incrementar (leitura de código de barras) soma à contagem já feita. */
    private static BigDecimal newCount(InventoryPhysicalItem item, UpdateInventoryItemCountRequest request) {
        BigDecimal quantity = request.countedQuantity() != null ? request.countedQuantity() : BigDecimal.ZERO;
        if (request.incrementMode()) {
            BigDecimal current = item.isCounted() ? item.getCountedQuantity() : BigDecimal.ZERO;
            quantity = current.add(quantity.compareTo(BigDecimal.ZERO) > 0 ? quantity : BigDecimal.ONE);
        }
        if (quantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("A quantidade contada não pode ser negativa.");
        }
        return quantity;
    }

    public InventorySessionDTO closeAndAdjustStock(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntity(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED) {
            throw new BusinessRuleException("Esta sessão de inventário já se encontra encerrada.");
        }
        if (session.getStatus() == InventoryStatus.CANCELLED) {
            throw new BusinessRuleException("Sessões canceladas não podem ser encerradas.");
        }

        Warehouse warehouse = warehouseGuard.warehouseToAdjust(session);

        session.recalculateTotals();
        for (InventoryPhysicalItem item : session.getItems()) {
            BigDecimal diff = item.adjustmentQuantity();
            if (diff.compareTo(BigDecimal.ZERO) != 0) {
                String desc = String.format("Ajuste de Inventário Físico (%s)", session.getInventoryNumber());
                inventoryService.registerMovement(item.getProduct(), warehouse, diff, "ADJUSTMENT", null, null, desc);
            }
        }

        session.setStatus(InventoryStatus.CLOSED);
        session.setEndDate(LocalDateTime.now());
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO cancelSession(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntity(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED) {
            throw new BusinessRuleException("Não é possível cancelar uma sessão de inventário já encerrada.");
        }
        session.setStatus(InventoryStatus.CANCELLED);
        session.setEndDate(LocalDateTime.now());
        return queryService.toDTO(sessionRepository.save(session), false);
    }
}
