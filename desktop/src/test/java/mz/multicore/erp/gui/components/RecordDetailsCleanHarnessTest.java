package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.printing.dto.TableExportRequest;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Harness of docs/DETALHES_REGISTO_SPEC.md: a clean details dialog for the person at the counter. */
class RecordDetailsCleanHarnessTest {

    private static JTable invoices() {
        Locale.setDefault(Locale.Category.FORMAT, mz.multicore.erp.architecture.format.DisplayLocale.NUMBERS);
        DefaultTableModel model = new DefaultTableModel(new String[]{"Nº Fatura", "Data", "Cliente", "Total", "Pago", "Estado"}, 0);
        model.addRow(new Object[]{"FT-2026/2", "2026-11-13", "Consumidor Final", new BigDecimal("1650.00"), new BigDecimal("0.00"), "Aprovado"});
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(3).setCellRenderer(TableCellRenderers.money());
        table.getColumnModel().getColumn(4).setCellRenderer(TableCellRenderers.money());
        return table;
    }

    @Test
    void dr01_dr02_fieldsFollowTheColumnsAndTheTableFormatting() {
        JTable table = invoices();
        var items = RecordDetailsPropertyExtractor.extractProperties(table, 0, null, null, null);

        assertThat(items).extracting(RecordDetailsDialog.PropertyItem::label)
                .containsExactly("Nº Fatura", "Data", "Cliente", "Total", "Pago", "Estado");
        assertThat(items).extracting(RecordDetailsDialog.PropertyItem::value)
                .contains("1.650,00 MT", "0,00 MT", "13/11/2026")
                .doesNotContain("1650.00");
        assertThat(RecordDetailsText.firstValue(table, 0, "Detalhes")).isEqualTo("FT-2026/2");
        assertThat(RecordDetailsText.contextLine(table, 0)).isEqualTo("Consumidor Final · 13/11/2026");
    }

    @Test
    void dr01_noCardinalsNorDeveloperWordsInTheDialogSources() throws Exception {
        Path dir = Path.of("src/main/java/mz/multicore/erp/gui/components");
        for (String file : List.of("RecordDetailsDialog.java", "RecordDetailsPropertyExtractor.java", "RecordDetailsExporter.java",
                "RecordDetailsTabBuilder.java", "RecordHistoryTab.java", "RecordDetailsText.java")) {
            String source = Files.readString(dir.resolve(file));
            assertThat(source).as(file).doesNotContain("\"#\"", "Linha #", "#\" +", "JSON", "Exportar TXT", "Tenant",
                    "Motor Canónico", "Atributo destacado", "Partilha Executiva");
        }
    }

    @Test
    void dr06_onlyRealReferencesAreSearched() {
        assertThat(RecordHistoryTab.searchable("FT-2026/2", false)).isEqualTo("FT-2026/2");
        assertThat(RecordHistoryTab.searchable("33", false)).isNull();
        assertThat(RecordHistoryTab.searchable("Consumidor Final", false)).isNull();
        assertThat(RecordHistoryTab.searchable("Consumidor Final", true)).isEqualTo("Consumidor Final");
        assertThat(RecordHistoryTab.searchable("—", true)).isNull();
        assertThat(RecordHistoryTab.noHistory("FT-2026/2")).isEqualTo("Ainda não existe nenhum histórico para FT-2026/2.");
        assertThat(RecordHistoryTab.noHistory(null)).isEqualTo("Ainda não existe nenhum histórico para este registo.");
    }

    @Test
    void dr07_dr08_copyAndPdfAreCleanAndCarryTheHistory() {
        var items = List.of(new RecordDetailsDialog.PropertyItem("Total", "1.650,00 MT"));
        var history = List.of(new AuditLogDTO(LocalDateTime.of(2026, 11, 13, 19, 47), "ana", "INVOICE_ISSUE",
                "Fatura FT-2026/2 emitida e aprovada.", null));

        String text = RecordDetailsExporter.plainText("FT-2026/2", "Consumidor Final · 13/11/2026", items, history);
        assertThat(text).startsWith("FT-2026/2\nConsumidor Final · 13/11/2026")
                .contains("Total: 1.650,00 MT", "Histórico", "13/11/2026 19:47")
                .doesNotContain("#", "====");

        TableExportRequest pdf = RecordDetailsExporter.pdfRequest("FT-2026/2", items, history);
        assertThat(pdf.headers()).containsExactly("Campo", "Valor");
        assertThat(pdf.rows()).hasSize(3);
        assertThat(pdf.rows().get(1)).containsExactly("Histórico", "");
        assertThat(pdf.rows().get(2).get(1)).contains("por ana").contains("FT-2026/2");
    }
}
