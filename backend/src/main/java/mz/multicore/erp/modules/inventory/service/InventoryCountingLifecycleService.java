package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.inventory.dto.CreateInventorySessionRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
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

/** Lifecycle of physical count sessions and the resulting stock adjustments. */
@Component
public class InventoryCountingLifecycleService {

    private final InventoryPhysicalSessionRepository sessionRepository;
    private final InventoryPhysicalItemRepository itemRepository;
    private final ProductLookup productLookup;
    private final InventoryCountingWarehouseGuard warehouseGuard;
    private final InventoryService inventoryService;
    private final InventoryCountingQueryService queryService;
    private final InventoryCountableStock countableStock;

    public InventoryCountingLifecycleService(InventoryPhysicalSessionRepository sessionRepository,
                                             InventoryPhysicalItemRepository itemRepository,
                                             ProductLookup productLookup,
                                             InventoryCountingWarehouseGuard warehouseGuard,
                                             InventoryService inventoryService,
                                             InventoryCountingQueryService queryService, InventoryCountableStock countableStock) {
        this.sessionRepository = sessionRepository;
        this.itemRepository = itemRepository;
        this.productLookup = productLookup;
        this.warehouseGuard = warehouseGuard;
        this.inventoryService = inventoryService;
        this.queryService = queryService;
        this.countableStock = countableStock;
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
            item.setExpectedQuantity(countableStock.of(companyId, product.getId(), warehouse.getId()));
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
        if (session.getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new BusinessRuleException("Só se registam contagens com a sessão em contagem (Ciclo da Sessão › Iniciar Contagem).");
        }

        InventoryPhysicalItem item = null;
        if (request.itemId() != null) {
            // Only an item of this session: an id from another session or company is treated as unknown.
            item = itemRepository.findById(request.itemId())
                    .filter(found -> found.getSession() != null && session.getId().equals(found.getSession().getId()))
                    .orElse(null);
        } else if (request.barcode() != null && !request.barcode().isBlank()) {
            // Barcode first; the field also takes the SKU, so products without a barcode can be counted.
            String code = request.barcode().trim();
            item = itemRepository.findBySessionIdAndBarcode(sessionId, code)
                    .or(() -> itemRepository.findFirstBySessionIdAndProductCodeIgnoreCase(sessionId, code))
                    .orElse(null);
        }
        if (item == null) {
            throw new BusinessRuleException("Item de inventário não encontrado para actualização.");
        }

        if (request.notes() != null) {
            item.setNotes(request.notes().trim());
        }
        if (request.countedQuantity() != null || request.incrementMode()) {
            fixExpectedAtCountTime(session, item, request);
            item.markCounted(InventoryCountRules.newCount(item, request), CurrentUserContext.getUsername(), LocalDateTime.now());
        }
        itemRepository.save(item);

        session.recalculateTotals();
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    /**
     * Expected quantity at counting time (SPEC-ICF §5.3): "set" fixes it at the warehouse's current stock; "increment"
     * fixes it only on the first reading. Old sessions without a warehouse keep the expected quantity from when they were opened.
     */
    private void fixExpectedAtCountTime(InventoryPhysicalSession session, InventoryPhysicalItem item,
                                        UpdateInventoryItemCountRequest request) {
        if (session.getWarehouse() == null || (request.incrementMode() && item.isCounted())) {
            return;
        }
        item.setExpectedQuantity(countableStock.of(session.getCompanyId(), item.getProduct().getId(), session.getWarehouse().getId()));
    }

    public InventorySessionDTO closeAndAdjustStock(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntity(sessionId, companyId);
        InventoryClosePlan plan = planToClose(session);
        if (!plan.hasCountedLines()) {
            throw new BusinessRuleException("Não há artigos contados para acertar.");
        }
        String desc = String.format("Ajuste de Inventário Físico (%s)", session.getInventoryNumber());
        for (InventoryPhysicalItem item : plan.adjustments()) {
            inventoryService.registerMovement(item.getProduct(), plan.warehouse(), item.adjustmentQuantity(),
                    "ADJUSTMENT", null, null, desc);
        }

        session.setStatus(InventoryStatus.CLOSED);
        session.setEndDate(LocalDateTime.now());
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    /** What closing would do, with the same rules as the close (SPEC-ICF §5.5); nothing is saved. */
    public InventoryClosePreviewDTO closePreview(Long sessionId, Long companyId) {
        return planToClose(queryService.getSessionEntity(sessionId, companyId)).toPreview();
    }

    private InventoryClosePlan planToClose(InventoryPhysicalSession session) {
        if (session.getStatus() == InventoryStatus.CLOSED) {
            throw new BusinessRuleException("Esta sessão de inventário já se encontra encerrada.");
        }
        if (session.getStatus() == InventoryStatus.CANCELLED) {
            throw new BusinessRuleException("Sessões canceladas não podem ser encerradas.");
        }
        return InventoryClosePlan.of(session, warehouseGuard.warehouseToAdjust(session));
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
