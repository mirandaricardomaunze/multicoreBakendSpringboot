package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.modules.pickup.service.PickupService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/** Material sold and still waiting for pickup is on the shelf: the count expects it, so it is no false surplus. */
class InventoryCountableStockTest {

    @Test
    void expectedCount_isSystemStockPlusMaterialWaitingForPickup() {
        InventoryCountingQueryService query = mock(InventoryCountingQueryService.class);
        PickupService pickups = mock(PickupService.class);
        when(query.warehouseStock(7L, 3L)).thenReturn(new BigDecimal("120"));
        when(pickups.pendingQuantity(1L, 7L, 3L)).thenReturn(new BigDecimal("80")); // 80 bags paid, not collected

        assertEquals(0, new BigDecimal("200").compareTo(new InventoryCountableStock(query, pickups).of(1L, 7L, 3L)));
    }
}
