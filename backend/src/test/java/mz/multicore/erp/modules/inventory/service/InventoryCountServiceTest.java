package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.inventory.dto.CreateStockAdjustmentRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryCountDTO;
import mz.multicore.erp.modules.inventory.model.InventoryCount;
import mz.multicore.erp.modules.inventory.model.InventoryCountLine;
import mz.multicore.erp.modules.inventory.model.InventoryCountStatus;
import mz.multicore.erp.modules.inventory.model.Stock;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import mz.multicore.erp.modules.inventory.repository.InventoryCountRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests of count session orchestration (IC-01..05): create DRAFT with one line per item,
 * apply (only counted lines generate an adjustment and the session closes), state guards, cancel.
 * Dependencies mocked; {@code InventoryService.adjustStock} is already tested; here the
 * orchestration is verified, not the adjustment itself.
 */
class InventoryCountServiceTest {

    private InventoryCountRepository inventoryCountRepository;
    private WarehouseRepository warehouseRepository;
    private InventoryService inventoryService;
    private AuditLogService auditLogService;
    private InventoryCountService service;

    private static final Long COMPANY_ID = 1L;
    private static final Long WAREHOUSE_ID = 10L;
    private Company company;
    private Warehouse warehouse;
    private Product p1;
    private Product p2;

    @BeforeEach
    void setUp() {
        inventoryCountRepository = mock(InventoryCountRepository.class);
        warehouseRepository = mock(WarehouseRepository.class);
        inventoryService = mock(InventoryService.class);
        auditLogService = mock(AuditLogService.class);
        service = new InventoryCountService(inventoryCountRepository, warehouseRepository, inventoryService, auditLogService);

        company = new Company();
        company.setId(COMPANY_ID);
        warehouse = new Warehouse();
        warehouse.setId(WAREHOUSE_ID);
        warehouse.setName("Loja");
        warehouse.setCompany(company);
        p1 = product(100L, "SKU1", "Arroz");
        p2 = product(200L, "SKU2", "Óleo");

        CurrentUserContext.setCurrentCompanyId(COMPANY_ID);
        CurrentUserContext.setCurrentUser("gestor", "ADMIN");

        when(inventoryCountRepository.save(any(InventoryCount.class))).thenAnswer(inv -> {
            InventoryCount c = inv.getArgument(0);
            if (c.getId() == null) c.setId(5L);
            return c;
        });
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    @Test
    void createSession_criaDraftComLinhaPorArtigo() {
        when(warehouseRepository.findById(WAREHOUSE_ID)).thenReturn(Optional.of(warehouse));
        when(inventoryService.getStocksByWarehouse(WAREHOUSE_ID))
                .thenReturn(List.of(stock(p1, new BigDecimal("10")), stock(p2, new BigDecimal("5"))));

        InventoryCountDTO dto = service.createSession(WAREHOUSE_ID, null);

        assertEquals("DRAFT", dto.status());
        assertEquals(2, dto.totalItems());
        assertEquals(0, dto.countedItems());
        verify(inventoryCountRepository).save(any(InventoryCount.class));
    }

    @Test
    void applySession_ajustaSoLinhasContadas_eFechaSessao() {
        InventoryCount count = draftWith(line(p1, new BigDecimal("8")), line(p2, null));
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));
        when(inventoryService.getStocksByWarehouse(WAREHOUSE_ID))
                .thenReturn(List.of(stock(p1, new BigDecimal("10")), stock(p2, new BigDecimal("5"))));

        InventoryCountDTO dto = service.applySession(5L);

        assertEquals("APPLIED", dto.status());
        ArgumentCaptor<CreateStockAdjustmentRequest> cap = ArgumentCaptor.forClass(CreateStockAdjustmentRequest.class);
        verify(inventoryService, times(1)).adjustStock(cap.capture());
        assertEquals(0, new BigDecimal("8").compareTo(cap.getValue().countedQuantity()));
        assertEquals(100L, cap.getValue().productId());
    }

    @Test
    void applySession_linhaContadaIgualAoSistema_naoGeraAjuste() {
        // p1 counted 10 = system 10 (no difference → does not call adjustStock, which would reject a zero delta);
        // p2 counted 3 ≠ system 5 → generates an adjustment. Applies anyway (no rollback).
        InventoryCount count = draftWith(line(p1, new BigDecimal("10")), line(p2, new BigDecimal("3")));
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));
        when(inventoryService.getStocksByWarehouse(WAREHOUSE_ID))
                .thenReturn(List.of(stock(p1, new BigDecimal("10")), stock(p2, new BigDecimal("5"))));

        InventoryCountDTO dto = service.applySession(5L);

        assertEquals("APPLIED", dto.status());
        ArgumentCaptor<CreateStockAdjustmentRequest> cap = ArgumentCaptor.forClass(CreateStockAdjustmentRequest.class);
        verify(inventoryService, times(1)).adjustStock(cap.capture());
        assertEquals(200L, cap.getValue().productId());
    }

    @Test
    void applySession_naoDraft_lanca() {
        InventoryCount count = draftWith(line(p1, new BigDecimal("8")));
        count.setStatus(InventoryCountStatus.APPLIED);
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));

        assertThrows(BusinessRuleException.class, () -> service.applySession(5L));
        verify(inventoryService, never()).adjustStock(any());
    }

    @Test
    void saveCounts_atualizaContagemDoArtigo() {
        InventoryCount count = draftWith(line(p1, null), line(p2, null));
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));

        InventoryCountDTO dto = service.saveCounts(5L, Map.of(100L, new BigDecimal("7")));

        assertEquals(1, dto.countedItems());
    }

    @Test
    void cancelSession_marcaCancelada() {
        InventoryCount count = draftWith(line(p1, null));
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));

        service.cancelSession(5L);

        assertEquals(InventoryCountStatus.CANCELLED, count.getStatus());
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private Product product(Long id, String sku, String name) {
        Product p = new Product();
        p.setId(id);
        p.setSku(sku);
        p.setName(name);
        return p;
    }

    @Test
    void salesBetweenCountAndApply_areNotWipedOut() {
        // Counted 8 when the system had 10 (2 missing). Before applying, 3 more were sold (system now 7).
        // Applying the difference found leaves 5; setting the count (8) would undo those 3 sales.
        InventoryCount count = draftWith(line(p1, null));
        when(inventoryCountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(count));
        when(inventoryService.getStocksByWarehouse(WAREHOUSE_ID)).thenReturn(List.of(stock(p1, new BigDecimal("10"))));
        service.saveCounts(5L, java.util.Map.of(100L, new BigDecimal("8")));

        when(inventoryService.getStocksByWarehouse(WAREHOUSE_ID)).thenReturn(List.of(stock(p1, new BigDecimal("7"))));
        service.applySession(5L);

        ArgumentCaptor<CreateStockAdjustmentRequest> cap = ArgumentCaptor.forClass(CreateStockAdjustmentRequest.class);
        verify(inventoryService).adjustStock(cap.capture());
        assertEquals(0, new BigDecimal("5").compareTo(cap.getValue().countedQuantity()));
    }

    private Stock stock(Product p, BigDecimal qty) {
        Stock s = new Stock();
        s.setProduct(p);
        s.setQuantity(qty);
        return s;
    }

    private InventoryCountLine line(Product p, BigDecimal counted) {
        InventoryCountLine l = new InventoryCountLine();
        l.setProduct(p);
        l.setCountedQuantity(counted);
        return l;
    }

    private InventoryCount draftWith(InventoryCountLine... lines) {
        InventoryCount c = new InventoryCount();
        c.setId(5L);
        c.setCompany(company);
        c.setWarehouse(warehouse);
        c.setStatus(InventoryCountStatus.DRAFT);
        for (InventoryCountLine l : lines) {
            l.setInventoryCount(c);
            c.getLines().add(l);
        }
        return c;
    }
}
