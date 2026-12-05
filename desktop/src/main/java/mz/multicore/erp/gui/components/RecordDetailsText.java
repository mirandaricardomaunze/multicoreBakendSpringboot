package mz.multicore.erp.gui.components;

import javax.swing.JTable;

/** Text of a table row for the details dialog, exactly as the table shows it (docs/DETALHES_REGISTO_SPEC.md DR-02). */
final class RecordDetailsText {

    private RecordDetailsText() {
    }

    /** The cell as the table shows it ("1.650,00 MT", "13/11/2026"), not the raw value ("1650.00"). */
    static String shown(JTable table, int viewRow, int viewColumn) {
        String text = CellText.displayed(table, table.convertRowIndexToModel(viewRow), viewColumn);
        return text == null ? "" : text.trim();
    }

    /** The first visible column's text, the record's name in every table ("FT-2026/2", "Armazém Beira"). */
    static String firstValue(JTable table, int row, String fallback) {
        for (int col = 0; col < table.getColumnCount(); col++) {
            if (RecordDetailsDialog.isHidden(table, col)) continue;
            String text = shown(table, row, col);
            return text.isBlank() || text.equals("—") ? fallback : text;
        }
        return fallback;
    }

    /** Who and when, under the title: "Consumidor Final · 13/11/2026". Empty when the table has neither. */
    static String contextLine(JTable table, int row) {
        String who = "", when = "";
        for (int col = 0; col < table.getColumnCount(); col++) {
            if (RecordDetailsDialog.isHidden(table, col) || table.getColumnName(col) == null) continue;
            String name = table.getColumnName(col).toLowerCase();
            String text = shown(table, row, col);
            if (who.isBlank() && (name.startsWith("cliente") || name.startsWith("fornecedor") || name.startsWith("colaborador"))) who = text;
            if (when.isBlank() && (name.equals("data") || name.startsWith("data "))) when = text;
        }
        if (who.isBlank()) return when;
        return when.isBlank() ? who : who + " · " + when;
    }
}
