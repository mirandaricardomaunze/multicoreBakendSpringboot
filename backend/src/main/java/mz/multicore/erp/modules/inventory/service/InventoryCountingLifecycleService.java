package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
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
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Manages physical counting sessions and their resulting stock adjustments. */
@Component
public class InventoryCountingLifecycleService {

    private final InventoryPhysicalSessionRepository sessionRepository;
    private final InventoryPhysicalItemRepository itemRepository;
    private final ProductLookup productLookup;
    private final WarehouseRepository warehouseRepository;
    private final InventoryService inventoryService;
    private final InventoryCountingQueryService queryService;

    public InventoryCountingLifecycleService(InventoryPhysicalSessionRepository sessionRepository,
                                             InventoryPhysicalItemRepository itemRepository,
                                             ProductLookup productLookup,
                                             WarehouseRepository warehouseRepository,
                                             InventoryService inventoryService,
                                             InventoryCountingQueryService queryService) {
        this.sessionRepository = sessionRepository;
        this.itemRepository = itemRepository;
        this.productLookup = productLookup;
        this.warehouseRepository = warehouseRepository;
        this.inventoryService = inventoryService;
        this.queryService = queryService;
    }

    public InventorySessionDTO createSession(CreateInventorySessionRequest request, Long companyId) {
        if (request.warehouseId() == null) {
            throw new BusinessRuleException("Seleccione o armazém da contagem.");
        }
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new BusinessRuleException("Armazém não encontrado."));
        if (warehouse.getCompany() == null || !companyId.equals(warehouse.getCompany().getId()) || !warehouse.isActive()) {
            throw new BusinessRuleException("Seleccione um armazém activo da empresa.");
        }
        if (sessionRepository.existsByCompanyIdAndWarehouseIdAndStatus(
                companyId, warehouse.getId(), InventoryStatus.IN_PROGRESS)) {
            throw new BusinessRuleException("Já existe uma sessão de inventário físico em curso. Conclua ou cancele a sessão activa antes de iniciar outra.");
        }
        long count = sessionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).size() + 1;
        String invNumber = String.format("INV-%d/%03d", LocalDateTime.now().getYear(), count);
        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setInventoryNumber(invNumber);
        session.setDescription(request.description() != null && !request.description().isBlank()
                ? request.description().trim()
                : "Inventário Físico de Stock");
        session.setBlindCounting(request.blindCounting());
        session.setStatus(InventoryStatus.DRAFT);
        session.setStartDate(LocalDateTime.now());
        session.setCompanyId(companyId);
        session.setWarehouseId(warehouse.getId());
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
            item.setExpectedQuantity(queryService.calculateStockInWarehouse(product.getId(), warehouse.getId()));
            item.setCountedQuantity(BigDecimal.ZERO);
            item.setUnitCost(product.getPurchasePrice() != null ? product.getPurchasePrice() : BigDecimal.ZERO);
            item.recalculate();
            session.getItems().add(item);
        }

        session.recalculateTotals();
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO startCounting(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntityForUpdate(sessionId, companyId);
        if (session.getStatus() != InventoryStatus.DRAFT) {
            throw new BusinessRuleException("Apenas inventários em estado de Rascunho podem ser iniciados.");
        }
        if (sessionRepository.existsByCompanyIdAndWarehouseIdAndStatus(
                companyId, session.getWarehouseId(), InventoryStatus.IN_PROGRESS)) {
            throw new BusinessRuleException("Já existe uma contagem em curso neste armazém.");
        }
        session.setStatus(InventoryStatus.IN_PROGRESS);
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO recordCount(Long sessionId, UpdateInventoryItemCountRequest request, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntityForUpdate(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED || session.getStatus() == InventoryStatus.CANCELLED) {
            throw new BusinessRuleException("Não é possível alterar a contagem de uma sessão já encerrada ou cancelada.");
        }
        InventoryPhysicalItem item = null;
        if (request.itemId() != null) {
            item = itemRepository.findByIdAndSessionId(request.itemId(), sessionId).orElse(null);
        } else if (request.barcode() != null && !request.barcode().isBlank()) {
            item = itemRepository.findBySessionIdAndBarcode(sessionId, request.barcode().trim()).orElse(null);
        }
        if (item == null) {
            throw new BusinessRuleException("Item de inventário não encontrado para actualização.");
        }
        BigDecimal newCount = request.countedQuantity() != null ? request.countedQuantity() : BigDecimal.ZERO;
        if (request.incrementMode()) {
            BigDecimal current = item.getCountedQuantity() != null ? item.getCountedQuantity() : BigDecimal.ZERO;
            newCount = current.add(newCount.compareTo(BigDecimal.ZERO) > 0 ? newCount : BigDecimal.ONE);
        }
        if (newCount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessRuleException("A quantidade contada não pode ser negativa.");
        }
        item.setCountedQuantity(newCount);
        item.setCounted(true);
        if (request.notes() != null) {
            item.setNotes(request.notes().trim());
        }
        item.recalculate();
        itemRepository.save(item);
        session.recalculateTotals();
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO closeAndAdjustStock(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntityForUpdate(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED) {
            throw new BusinessRuleException("Esta sessão de inventário já se encontra encerrada.");
        }
        if (session.getStatus() == InventoryStatus.CANCELLED) {
            throw new BusinessRuleException("Sessões canceladas não podem ser encerradas.");
        }

        if (session.getWarehouseId() == null) {
            throw new BusinessRuleException("Esta sessão antiga não tem armazém definido. Abra uma nova contagem por armazém.");
        }
        Warehouse warehouse = warehouseRepository.findById(session.getWarehouseId())
                .orElseThrow(() -> new BusinessRuleException("Armazém da contagem não encontrado."));
        if (warehouse.getCompany() == null || !companyId.equals(warehouse.getCompany().getId())) {
            throw new BusinessRuleException("O armazém da contagem não pertence à empresa activa.");
        }
        for (InventoryPhysicalItem item : session.getItems()) {
            if (!item.isCounted()) {
                continue;
            }
            item.setExpectedQuantity(queryService.calculateStockInWarehouseForUpdate(item.getProduct().getId(), warehouse.getId()));
            item.recalculate();
            BigDecimal diff = item.getDifference();
            if (diff != null && diff.compareTo(BigDecimal.ZERO) != 0) {
                String desc = String.format("Ajuste de Inventário Físico (%s)", session.getInventoryNumber());
                inventoryService.registerMovement(item.getProduct(), warehouse, diff, "ADJUSTMENT", null, null, desc);
            }
        }

        session.recalculateTotals();
        session.setStatus(InventoryStatus.CLOSED);
        session.setEndDate(LocalDateTime.now());
        return queryService.toDTO(sessionRepository.save(session), false);
    }

    public InventorySessionDTO cancelSession(Long sessionId, Long companyId) {
        InventoryPhysicalSession session = queryService.getSessionEntityForUpdate(sessionId, companyId);
        if (session.getStatus() == InventoryStatus.CLOSED) {
            throw new BusinessRuleException("Não é possível cancelar uma sessão de inventário já encerrada.");
        }
        session.setStatus(InventoryStatus.CANCELLED);
        session.setEndDate(LocalDateTime.now());
        return queryService.toDTO(sessionRepository.save(session), false);
    }
}
