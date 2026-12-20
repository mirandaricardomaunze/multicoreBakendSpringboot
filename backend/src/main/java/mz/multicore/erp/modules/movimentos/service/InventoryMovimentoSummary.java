package mz.multicore.erp.modules.movimentos.service;

import mz.multicore.erp.modules.inventory.model.InventoryPhysicalItem;
import mz.multicore.erp.modules.inventory.model.InventoryPhysicalSession;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.stream.Collectors;

/** Pure functions that summarise a closed physical-inventory session as a commercial movement. */
public final class InventoryMovimentoSummary {

    private InventoryMovimentoSummary() {
    }

    /** Adjusted articles with their signed difference, e.g. "Arroz (+2), Açúcar (-1)"; uncounted or equal ones are left out. */
    public static String summarizeInventory(InventoryPhysicalSession s) {
        if (s == null || s.getItems() == null) return "";
        return s.getItems().stream()
                .filter(i -> i.adjustmentQuantity() != null && i.adjustmentQuantity().signum() != 0)
                .map(i -> i.getProductName() + " (" + (i.adjustmentQuantity().signum() > 0 ? "+" : "")
                        + i.adjustmentQuantity().stripTrailingZeros().toPlainString() + ")")
                .collect(Collectors.joining(", "));
    }

    /** Net stock adjustment of the session (surpluses minus shortages of the counted articles). */
    public static BigDecimal sumInventoryQty(InventoryPhysicalSession s) {
        if (s == null || s.getItems() == null) return BigDecimal.ZERO;
        return s.getItems().stream()
                .map(InventoryPhysicalItem::adjustmentQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
