package mz.multicore.erp.gui.components;

import javax.swing.JLabel;
import javax.swing.JTable;
import java.awt.Component;
import java.math.BigDecimal;

/**
 * A cell's text exactly as the screen shows it: {@code "1.460,00 MT"} and not {@code "1460.00"}.
 *
 * <p>The table model keeps the raw value, because actions and sorting need it. Anyone who
 * repeats it outside the table (PDF export, peek panel) must go through here, otherwise it diverges from
 * the screen. See {@code FORMATO_NUMERICO_SPEC} FN-08 and FN-09.</p>
 */
public final class CellText {

    private CellText() {
    }

    /** Cell of a model row, by view column. */
    public static String displayed(JTable table, int modelRow, int viewColumn) {
        Object value = table.getModel().getValueAt(modelRow, table.convertColumnIndexToModel(viewColumn));
        int viewRow = modelRow < table.getModel().getRowCount() ? table.convertRowIndexToView(modelRow) : -1;
        return rendered(table, value, Math.max(0, viewRow), viewColumn);
    }

    /** A model value, by model column; hidden columns keep the base format. */
    public static String of(JTable table, Object value, int modelColumn) {
        if (table == null || modelColumn < 0 || modelColumn >= table.getModel().getColumnCount()) {
            return plain(value);
        }
        int viewColumn = table.convertColumnIndexToView(modelColumn);
        if (viewColumn < 0) return plain(value);
        return rendered(table, value, 0, viewColumn);
    }

    /** Without a table: numbers with decimal comma and thousands dot; integer identifiers left intact. */
    public static String plain(Object value) {
        if (value == null) return "—";
        if (value instanceof BigDecimal decimal) return TableCellRenderers.format(decimal, 2, "");
        if (value instanceof Double || value instanceof Float) {
            return TableCellRenderers.format(new BigDecimal(value.toString()), 2, "");
        }
        return plainText(RecordDetailsDialog.valueText(value));
    }

    private static String rendered(JTable table, Object value, int viewRow, int viewColumn) {
        if (value == null) return "";
        try {
            Component cell = table.getCellRenderer(viewRow, viewColumn)
                    .getTableCellRendererComponent(table, value, false, false, viewRow, viewColumn);
            if (cell instanceof JLabel label && label.getText() != null
                    && !label.getText().equals(String.valueOf(value))) {
                return plainText(label.getText());
            }
        } catch (RuntimeException ignored) {
            // A renderer that depends on the view state must not prevent reading.
        }
        return plain(value);
    }

    static String plainText(String text) {
        if (text == null) return "";
        if (!text.regionMatches(true, 0, "<html>", 0, 6)) return text.trim();
        return text.replaceAll("(?i)<br\\s*/?>", " ").replaceAll("<[^>]*>", "")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replaceAll("\\s+", " ").trim();
    }
}
