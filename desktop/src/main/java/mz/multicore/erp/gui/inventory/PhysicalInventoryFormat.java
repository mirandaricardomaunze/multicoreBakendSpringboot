package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.TableCellRenderers;
import mz.multicore.erp.gui.components.UIHelper;

import java.math.BigDecimal;

/** Project number format (1.460,00) for Physical Inventory; never {@code String.format} (SPEC-ICF §4.3). */
final class PhysicalInventoryFormat {

    static final String HIDDEN = "***";

    private PhysicalInventoryFormat() {}

    /** Quantity with 2 decimal places, or 3 when the count has them; the text is read back by the parser. */
    static String quantity(BigDecimal value) {
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        int scale = Math.max(2, Math.min(PhysicalInventoryCountParser.MAX_SCALE, v.stripTrailingZeros().scale()));
        return TableCellRenderers.format(v, scale, "");
    }

    /** Difference with explicit sign (+2,00 / -3,00); empty (hidden from the counter) shows {@value #HIDDEN}. */
    static String signedQuantity(BigDecimal value) {
        return value == null ? HIDDEN : sign(value) + quantity(value);
    }

    static String signedMoney(BigDecimal value) {
        return value == null ? HIDDEN : sign(value) + TableCellRenderers.format(value, 2, "");
    }

    static String money(BigDecimal value) {
        return TableCellRenderers.format(value == null ? BigDecimal.ZERO : value, 2, "");
    }

    static String kpiMoney(BigDecimal value) {
        return value == null ? HIDDEN : UIHelper.formatMzn(value);
    }

    private static String sign(BigDecimal value) {
        return value.signum() > 0 ? "+" : "";
    }
}
