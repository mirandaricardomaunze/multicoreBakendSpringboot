package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.TableCellRenderers;
import mz.multicore.erp.gui.components.UIHelper;

import java.math.BigDecimal;

/** Formato numérico do projecto (1.460,00) para o Inventário Físico — nunca {@code String.format} (SPEC-ICF §4.3). */
final class PhysicalInventoryFormat {

    static final String HIDDEN = "***";

    private PhysicalInventoryFormat() {}

    /** Quantidade com 2 casas, ou 3 quando o contado as tem; o texto volta a ser lido pelo parser. */
    static String quantity(BigDecimal value) {
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        int scale = Math.max(2, Math.min(PhysicalInventoryCountParser.MAX_SCALE, v.stripTrailingZeros().scale()));
        return TableCellRenderers.format(v, scale, "");
    }

    /** Diferença com sinal explícito (+2,00 / -3,00); vazio (oculto ao contador) mostra {@value #HIDDEN}. */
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
