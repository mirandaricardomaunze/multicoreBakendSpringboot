package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.QuickPeekPanel;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * Side panel of a physical-inventory line: a plain status (por contar, falta, sobra, sem diferença) in a
 * readable colour, and shortages in red / surpluses in green instead of a uniform blue.
 */
final class PhysicalInventoryPeek {

    static final String NOT_COUNTED = "Por contar";
    static final String SHORTAGE = "Falta";
    static final String SURPLUS = "Sobra";
    static final String NO_DIFFERENCE = "Sem diferença";
    static final String COUNTED = "Contado";

    private PhysicalInventoryPeek() {
    }

    /** Status of a line from what the table shows (difference column, or "***" when hidden from counters). */
    static String status(String counted, String difference) {
        if (counted == null || counted.isBlank()) return NOT_COUNTED;
        if (difference == null || PhysicalInventoryFormat.HIDDEN.equals(difference)) return COUNTED;
        if (difference.startsWith("-")) return SHORTAGE;
        if (difference.startsWith("+")) return SURPLUS;
        return NO_DIFFERENCE;
    }

    static Color tone(String status) {
        return switch (status) {
            case SHORTAGE -> UIHelper.REJECTED_RED;
            case SURPLUS, NO_DIFFERENCE -> UIHelper.APPROVED_GREEN;
            case COUNTED -> UIHelper.ACCENT_BLUE;
            default -> UIHelper.PENDING_YELLOW;
        };
    }

    static void populate(QuickPeekPanel peek, DefaultTableModel model, int row) {
        if (peek == null || model == null || row < 0 || row >= model.getRowCount()) return;
        String counted = text(model.getValueAt(row, 3));
        String difference = text(model.getValueAt(row, 4));
        String status = status(counted, difference);
        Color tone = tone(status);
        Color figures = SHORTAGE.equals(status) || SURPLUS.equals(status) ? tone : UIHelper.TEXT_LIGHT;

        peek.setHeaderIcon("fas-boxes", UIHelper.ACCENT_BLUE);
        peek.setTitle(text(model.getValueAt(row, 1)));
        peek.setSubtitle("SKU: " + text(model.getValueAt(row, 0)));
        peek.setStatus(status, tone);
        peek.setItems(List.of(
                new QuickPeekPanel.PeekItem("Qtd Sistema", peek.cell(model.getValueAt(row, 2), 2), false),
                new QuickPeekPanel.PeekItem("Qtd Contada", counted.isBlank() ? NOT_COUNTED : peek.cell(counted, 3), false),
                new QuickPeekPanel.PeekItem("Diferença", peek.cell(model.getValueAt(row, 4), 4), true, figures),
                new QuickPeekPanel.PeekItem("Impacto Financeiro", peek.cell(model.getValueAt(row, 6), 6), true, figures)));
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
