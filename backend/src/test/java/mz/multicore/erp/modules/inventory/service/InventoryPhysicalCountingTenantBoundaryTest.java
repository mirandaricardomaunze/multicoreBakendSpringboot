package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalItemRepository;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import mz.multicore.erp.modules.inventory.repository.StockRepository;
import mz.multicore.erp.modules.inventory.repository.WarehouseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class InventoryPhysicalCountingTenantBoundaryTest {

    @AfterEach
    void clearContext() {
        CurrentUserContext.clear();
    }

    @Test
    void itemFromAnotherSessionCannotBeCounted() {
        CurrentUserContext.setCurrentCompanyId(1L);
        CurrentUserContext.setCurrentUser("operador", "OPERATOR");
        InventoryPhysicalSessionRepository sessions = mock(InventoryPhysicalSessionRepository.class);
        InventoryPhysicalItemRepository items = mock(InventoryPhysicalItemRepository.class);
        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setId(10L);
        session.setCompanyId(1L);
        when(sessions.findForUpdateByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(session));
        when(items.findById(99L)).thenReturn(Optional.of(new InventoryPhysicalItem()));

        InventoryPhysicalCountingService service = new InventoryPhysicalCountingService(
                sessions, items, mock(ProductLookup.class), mock(StockRepository.class),
                mock(WarehouseRepository.class), mock(InventoryService.class));
        UpdateInventoryItemCountRequest request = new UpdateInventoryItemCountRequest(
                99L, BigDecimal.ONE, null, false, null);

        assertThrows(BusinessRuleException.class, () -> service.recordCount(10L, request, 1L));
        verify(items).findByIdAndSessionId(99L, 10L);
        verify(items, never()).findById(99L);
        verify(items, never()).save(any());
        verify(sessions, never()).save(any());
    }

    @Test
    void blindSessionHidesExpectedStockAndDifferencesUntilClosed() {
        InventoryCountingQueryService query = new InventoryCountingQueryService(
                mock(InventoryPhysicalSessionRepository.class), mock(StockRepository.class));
        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setBlindCounting(true);
        session.setStatus(InventoryStatus.IN_PROGRESS);
        Product product = new Product();
        product.setId(20L);
        InventoryPhysicalItem item = new InventoryPhysicalItem();
        item.setProduct(product);
        item.setExpectedQuantity(new BigDecimal("10"));
        item.setCountedQuantity(new BigDecimal("8"));
        item.setCounted(true);
        item.setUnitCost(new BigDecimal("100"));
        item.recalculate();
        session.getItems().add(item);
        session.recalculateTotals();

        InventorySessionDTO open = query.toDTO(session, false);
        assertEquals(0, open.items().get(0).expectedQuantity().signum());
        assertEquals(0, open.items().get(0).difference().signum());
        assertEquals(0, open.items().get(0).financialImpact().signum());
        assertEquals(0, open.totalDeficitValue().signum());

        session.setStatus(InventoryStatus.CLOSED);
        InventorySessionDTO closed = query.toDTO(session, false);
        assertEquals(new BigDecimal("10"), closed.items().get(0).expectedQuantity());
        assertEquals(new BigDecimal("-2"), closed.items().get(0).difference());
        assertEquals(new BigDecimal("200"), closed.totalDeficitValue());
    }

    @Test
    void cannotStartSecondCountInSameWarehouse() {
        CurrentUserContext.setCurrentCompanyId(1L);
        CurrentUserContext.setCurrentUser("gestor", "MANAGER");
        InventoryPhysicalSessionRepository sessions = mock(InventoryPhysicalSessionRepository.class);
        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setId(10L);
        session.setCompanyId(1L);
        session.setWarehouseId(20L);
        session.setStatus(InventoryStatus.DRAFT);
        when(sessions.findForUpdateByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(session));
        when(sessions.existsByCompanyIdAndWarehouseIdAndStatus(1L, 20L, InventoryStatus.IN_PROGRESS))
                .thenReturn(true);
        InventoryPhysicalCountingService service = new InventoryPhysicalCountingService(
                sessions, mock(InventoryPhysicalItemRepository.class), mock(ProductLookup.class),
                mock(StockRepository.class), mock(WarehouseRepository.class), mock(InventoryService.class));

        assertThrows(BusinessRuleException.class, () -> service.startCounting(10L, 1L));
        verify(sessions, never()).save(any());
    }
}
