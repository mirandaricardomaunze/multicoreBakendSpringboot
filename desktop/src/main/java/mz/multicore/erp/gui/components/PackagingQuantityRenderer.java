package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.quantity.PackagingComposition;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import java.awt.Component;
import java.math.BigDecimal;
import java.util.function.IntFunction;

/** A quantity cell in units that also reads in boxes: "749,00 · 10 cx · 2 emb · 5 un" (CADASTRO_POR_CAIXAS_SPEC §6.2). */
public final class PackagingQuantityRenderer extends DefaultTableCellRenderer {

    private final transient TableCellRenderer units = TableCellRenderers.quantity();
    private final transient IntFunction<PackagingComposition> compositionOfModelRow;

    public PackagingQuantityRenderer(IntFunction<PackagingComposition> compositionOfModelRow) {
        this.compositionOfModelRow = compositionOfModelRow;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
        Component cell = units.getTableCellRendererComponent(table, value, selected, focus, row, column);
        BigDecimal quantity = value instanceof BigDecimal decimal ? decimal : parse(value);
        String boxes = PackagingBreakdown.of(quantity, compositionOfModelRow.apply(table.convertRowIndexToModel(row)));
        if (cell instanceof JLabel label && !boxes.isEmpty()) label.setText(label.getText() + " · " + boxes);
        return cell;
    }

    private static BigDecimal parse(Object value) {
        try {
            return value == null ? null : new BigDecimal(value.toString().trim().replace(',', '.'));
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }
}
