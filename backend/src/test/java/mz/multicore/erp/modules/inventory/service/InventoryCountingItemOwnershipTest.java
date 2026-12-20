package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.modules.comercial.service.ProductLookup;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalItemRepository;
import mz.multicore.erp.modules.inventory.repository.InventoryPhysicalSessionRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** A count may only change items of the session it was sent to — never another company's session. */
class InventoryCountingItemOwnershipTest {

    private final InventoryPhysicalSessionRepository sessionRepository = mock(InventoryPhysicalSessionRepository.class);
    private final InventoryPhysicalItemRepository itemRepository = mock(InventoryPhysicalItemRepository.class);
    private final InventoryCountingQueryService queryService = mock(InventoryCountingQueryService.class);
    private final InventoryCountingLifecycleService service = new InventoryCountingLifecycleService(
            sessionRepository, itemRepository, mock(ProductLookup.class), mock(InventoryCountingWarehouseGuard.class),
            mock(InventoryService.class), queryService, mock(InventoryCountableStock.class));

    @Test
    void recordCount_itemOfAnotherSession_isRejectedAndUntouched() {
        InventoryPhysicalSession mine = session(10L);
        InventoryPhysicalSession foreign = session(99L);
        InventoryPhysicalItem foreignItem = item(500L, foreign, "7");
        when(queryService.getSessionEntity(10L, 1L)).thenReturn(mine);
        when(itemRepository.findById(500L)).thenReturn(Optional.of(foreignItem));

        assertThrows(BusinessRuleException.class, () -> service.recordCount(10L, request(500L, "3"), 1L));

        assertEquals(new BigDecimal("7"), foreignItem.getCountedQuantity());
        verify(itemRepository, never()).save(any());
    }

    @Test
    void recordCount_itemOfThisSession_isRecorded() {
        InventoryPhysicalSession mine = session(10L);
        InventoryPhysicalItem item = item(501L, mine, "0");
        when(queryService.getSessionEntity(10L, 1L)).thenReturn(mine);
        when(itemRepository.findById(501L)).thenReturn(Optional.of(item));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.recordCount(10L, request(501L, "3"), 1L);

        assertEquals(new BigDecimal("3"), item.getCountedQuantity());
    }

    @Test
    void recordCount_bySkuWhenNoBarcodeMatches_isRecorded() {
        InventoryPhysicalSession mine = session(10L);
        InventoryPhysicalItem item = item(502L, mine, "0");
        when(queryService.getSessionEntity(10L, 1L)).thenReturn(mine);
        when(itemRepository.findInSessionByCode(10L, "AGT-1")).thenCallRealMethod(); // barcode, then SKU
        when(itemRepository.findBySessionIdAndBarcode(10L, "AGT-1")).thenReturn(Optional.empty());
        when(itemRepository.findFirstBySessionIdAndProductCodeIgnoreCase(10L, "AGT-1")).thenReturn(Optional.of(item));
        when(sessionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.recordCount(10L, new UpdateInventoryItemCountRequest(null, new BigDecimal("4"), " AGT-1 ", false, null), 1L);

        assertEquals(new BigDecimal("4"), item.getCountedQuantity());
    }

    @Test
    void recordCount_unknownCode_isRejected() {
        when(queryService.getSessionEntity(10L, 1L)).thenReturn(session(10L));
        when(itemRepository.findInSessionByCode(10L, "X")).thenCallRealMethod(); // barcode, then SKU
        when(itemRepository.findBySessionIdAndBarcode(10L, "X")).thenReturn(Optional.empty());
        when(itemRepository.findFirstBySessionIdAndProductCodeIgnoreCase(10L, "X")).thenReturn(Optional.empty());

        assertThrows(BusinessRuleException.class,
                () -> service.recordCount(10L, new UpdateInventoryItemCountRequest(null, BigDecimal.ONE, "X", false, null), 1L));
        verify(itemRepository, never()).save(any());
    }

    private static InventoryPhysicalSession session(Long id) {
        InventoryPhysicalSession session = new InventoryPhysicalSession();
        session.setId(id);
        session.setStatus(InventoryStatus.IN_PROGRESS);
        return session;
    }

    private static InventoryPhysicalItem item(Long id, InventoryPhysicalSession session, String counted) {
        InventoryPhysicalItem item = new InventoryPhysicalItem();
        item.setId(id);
        item.setSession(session);
        item.setCountedQuantity(new BigDecimal(counted));
        return item;
    }

    private static UpdateInventoryItemCountRequest request(Long itemId, String quantity) {
        return new UpdateInventoryItemCountRequest(itemId, new BigDecimal(quantity), null, false, null);
    }
}
