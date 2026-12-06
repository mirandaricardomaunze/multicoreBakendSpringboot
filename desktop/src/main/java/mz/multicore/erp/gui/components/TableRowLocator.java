package mz.multicore.erp.gui.components;

import javax.swing.JTable;
import java.util.function.IntPredicate;

/**
 * Finds a model row in a listing and brings it into view: clears the table filters when they hide it and moves
 * the client pagination to its page. Used when another screen asks to "open" a record of the list.
 */
public final class TableRowLocator {

    private TableRowLocator() {}

    /** Selects the first model row that matches; {@code false} when no row of the model matches. */
    public static boolean select(JTable table, IntPredicate modelRowMatches) {
        for (int row = 0; row < table.getModel().getRowCount(); row++) {
            if (!modelRowMatches.test(row)) continue;
            if (table.convertRowIndexToView(row) < 0) TableFilter.clear(table);
            ClientTablePagination.reveal(table, row);
            int view = table.convertRowIndexToView(row);
            if (view < 0) return false;
            table.setRowSelectionInterval(view, view);
            table.scrollRectToVisible(table.getCellRect(view, 0, true));
            return true;
        }
        return false;
    }
}
