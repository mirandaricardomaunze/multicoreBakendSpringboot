package mz.multicore.erp.modules.inventory.service;

import mz.multicore.erp.architecture.security.PermissionGuard;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryStatus;

/**
 * Who sees the system values in a physical count (SPEC-ICF §4.2): ADMIN and MANAGER always; other
 * profiles only after the session is {@code CLOSED}. Until then they receive empty expected, difference and
 * impact, and the session is flagged as hidden. The {@code blind_counting} column no longer decides.
 */
final class InventoryCountingVisibility {

    private InventoryCountingVisibility() {
    }

    static boolean showsSystemFigures(InventoryStatus status) {
        return status == InventoryStatus.CLOSED || PermissionGuard.isManagerOrAdmin();
    }

    static InventorySessionDTO hideSystemFigures(InventorySessionDTO s) {
        return new InventorySessionDTO(
                s.id(), s.inventoryNumber(), s.description(), s.status(), true, s.startDate(), s.endDate(),
                s.companyId(), s.totalItems(), s.itemsCounted(), null, null, null,
                s.items().stream().map(InventoryCountingVisibility::hideSystemFigures).toList(), s.notes(),
                s.warehouseId(), s.warehouseName());
    }

    private static InventoryItemDTO hideSystemFigures(InventoryItemDTO i) {
        return new InventoryItemDTO(i.id(), i.productId(), i.productCode(), i.productName(), i.barcode(),
                null, i.countedQuantity(), null, i.unitCost(), null, i.notes(), i.counted());
    }

    /** Whoever counts sees sessions being counted and closed results, never drafts or cancelled ones (SPEC-ICF §5.4). */
    static boolean counterSees(InventorySessionDTO session) {
        return session.status() == InventoryStatus.IN_PROGRESS || session.status() == InventoryStatus.CLOSED;
    }
}
