package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Local preview of an accepted count (SPEC-ICF §4.3): recalculates the line's difference and impact and the
 * session KPIs before the server's response, which then confirms. It only calculates what the server sent:
 * the counter receives empty expected values and totals (§4.2), and those stay empty.
 */
final class PhysicalInventoryCountPreview {

    private PhysicalInventoryCountPreview() {}

    static InventorySessionDTO withCount(InventorySessionDTO session, Long itemId, BigDecimal counted) {
        List<InventoryItemDTO> items = new ArrayList<>(session.items().size());
        for (InventoryItemDTO item : session.items()) {
            items.add(item.id() != null && item.id().equals(itemId) ? recount(item, counted) : item);
        }
        int countedItems = (int) items.stream()
                .filter(InventoryItemDTO::counted).count();
        boolean moneyVisible = !session.blindCounting() && session.totalSurplusValue() != null
                && items.stream().allMatch(i -> i.financialImpact() != null);
        BigDecimal surplus = moneyVisible ? sumImpact(items, 1) : session.totalSurplusValue();
        BigDecimal deficit = moneyVisible ? sumImpact(items, -1).abs() : session.totalDeficitValue();
        BigDecimal net = moneyVisible ? surplus.subtract(deficit) : session.netFinancialImpact();
        return new InventorySessionDTO(session.id(), session.inventoryNumber(), session.description(),
                session.status(), session.blindCounting(), session.startDate(), session.endDate(),
                session.companyId(), session.totalItems(), countedItems, surplus, deficit, net,
                List.copyOf(items), session.notes());
    }

    /** Difference and impact null: the DTO constructor recalculates them only if the expected value is known. */
    private static InventoryItemDTO recount(InventoryItemDTO item, BigDecimal counted) {
        return new InventoryItemDTO(item.id(), item.productId(), item.productCode(), item.productName(),
                item.barcode(), item.expectedQuantity(), counted, null, item.unitCost(), null, item.notes(), true);
    }

    private static BigDecimal sumImpact(List<InventoryItemDTO> items, int sign) {
        return items.stream().map(InventoryItemDTO::financialImpact)
                .filter(v -> v.signum() == sign).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
