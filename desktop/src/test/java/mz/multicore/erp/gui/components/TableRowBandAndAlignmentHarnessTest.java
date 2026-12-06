package mz.multicore.erp.gui.components;

import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness of docs/TABELAS_CONSISTENCIA_SPEC.md TC-18 to TC-20 (live review, 2026-12-04). */
class TableRowBandAndAlignmentHarnessTest {

    private static JTable table() {
        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Nome", "NUIT / NIF", "Responsável", "Telefone", "Qtd", "Estado", "Total"}, 0);
        model.addRow(new Object[]{"Loja A", "400123456", "—", "841234567", "2,00", "Cancelado", "1.100,00 MT"});
        model.addRow(new Object[]{"Loja B", "400654321", "—", "—", "1,00", "Aprovado", "550,00 MT"});
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(4).setCellRenderer(TableCellRenderers.quantity());
        table.getColumnModel().getColumn(5).setCellRenderer(TableCellRenderers.status());
        table.getColumnModel().getColumn(6).setCellRenderer(TableCellRenderers.money());
        return table;
    }

    @Test
    void tc18_identifiersAndEmptyColumnsReadAsText() {
        JTable table = table();

        assertThat(UiTableCellStyler.isNumericColumn(table, 1)).as("NUIT").isFalse();
        assertThat(UiTableCellStyler.isNumericColumn(table, 2)).as("coluna só com —").isFalse();
        assertThat(UiTableCellStyler.isNumericColumn(table, 3)).as("Telefone").isFalse();
        assertThat(UiTableCellStyler.isNumericColumn(table, 6)).as("Total").isTrue();
    }

    @Test
    void tc19_attentionTintCoversEveryCellOfTheRow() {
        JTable table = table();
        Color plainCell = background(table, 0, 0);

        assertThat(background(table, 0, 4)).as("Qtd").isEqualTo(plainCell);
        assertThat(background(table, 0, 5)).as("Estado").isEqualTo(plainCell);
        assertThat(background(table, 0, 6)).as("Total").isEqualTo(plainCell);
        assertThat(background(table, 1, 6)).as("linha normal fica na risca").isEqualTo(background(table, 1, 0));
        assertThat(plainCell).as("linha cancelada é tingida").isNotEqualTo(UIHelper.BG_CARD);
    }

    @Test
    void tc20_noTableScrollsWithoutTheSharedStyle() throws java.io.IOException {
        java.nio.file.Path gui = java.nio.file.Path.of("src", "main", "java", "mz", "multicore", "erp", "gui");
        java.util.regex.Pattern bare = java.util.regex.Pattern.compile("add\\(new JScrollPane\\(\\w*[Tt]able\\)");
        java.util.List<String> offenders;
        try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(gui)) {
            offenders = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return bare.matcher(java.nio.file.Files.readString(p)).find();
                        } catch (java.io.IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .map(p -> gui.relativize(p).toString())
                    .toList();
        }
        assertThat(offenders).as("tabelas sem UIHelper.styledScroll ficam sem estado vazio nem navegação").isEmpty();
    }

    private static Color background(JTable table, int row, int col) {
        Component c = table.prepareRenderer(table.getCellRenderer(row, col), row, col);
        return c.getBackground();
    }
}
