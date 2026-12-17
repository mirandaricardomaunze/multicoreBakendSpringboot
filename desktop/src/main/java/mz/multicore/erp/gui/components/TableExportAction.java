package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.PrintApiClient;
import mz.multicore.erp.modules.printing.dto.TableExportRequest;

import javax.swing.JTable;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

/**
 * "Exportar PDF" of a list, in one single place for all screens.
 *
 * <p>The desktop used to draw these exports on its own and the sheets came out <b>without the company
 * data</b>: no name, no NUIT, no address. Paper that does not say who issued it, contrary to what
 * {@code DADOS_EMPRESA_DOCUMENTOS_SPEC} requires of every printable document. The company lives
 * on the server (the desktop is a thin client), so the list is sent up and a PDF comes back, with the same
 * header as the invoice and the delivery note.</p>
 *
 * <p>It carries <b>what the operator filtered</b>, all pages: pagination is for reading, it does not define
 * what gets exported. See {@link ClientTablePagination#filteredModelRows(JTable)}.</p>
 */
public final class TableExportAction {

    private TableExportAction() {
    }

    /**
     * Exports the visible list and opens the print modal.
     *
     * @param owner    component over which the progress and the modal appear
     * @param table    table to export (filters respected, pagination ignored)
     * @param title    report title, as it appears in the PDF (e.g. {@code "Clientes"})
     * @param baseName base file name (e.g. {@code "clientes"}); gets the {@code -export} suffix
     */
    public static void export(Component owner, PrintApiClient printApiClient, JTable table,
                              String title, String baseName) {
        if (printApiClient == null) {
            ToastManager.show(owner, FeedbackType.ERROR,
                    "Exportação indisponível: o cliente de impressão não está ligado.");
            return;
        }
        List<Integer> rows = ClientTablePagination.filteredModelRows(table);
        if (rows.isEmpty()) {
            ToastManager.show(owner, FeedbackType.WARNING, "Não existem dados na vista actual para exportar.");
            return;
        }
        TableExportRequest request = snapshot(title, table, rows);
        Long companyId = CurrentUserContext.getCurrentCompanyId();

        UIHelper.runWithProgress(owner, "A gerar o PDF da listagem…",
                () -> printApiClient.renderTable(companyId, request),
                pdf -> PrintPreviewDialog.show(owner, pdf, baseName + "-export", title),
                error -> UserErrors.toast(owner, "exportar", error));
    }

    /**
     * What is on screen, as text. Cells go already formatted: it is what the operator read, and what
     * they expect to find again on paper.
     */
    static TableExportRequest snapshot(String title, JTable table, List<Integer> modelRows) {
        int columns = table.getColumnCount();
        List<String> headers = new ArrayList<>(columns);
        for (int column = 0; column < columns; column++) {
            headers.add(table.getColumnName(column));
        }
        List<List<String>> rows = new ArrayList<>(modelRows.size());
        for (int row : modelRows) {
            List<String> cells = new ArrayList<>(columns);
            for (int column = 0; column < columns; column++) {
                cells.add(displayedText(table, row, column));
            }
            rows.add(cells);
        }
        return new TableExportRequest(title, headers, rows);
    }

    /** The text the column shows: "1.460,00 MT" and not "1460.00". See {@link CellText}. */
    static String displayedText(JTable table, int modelRow, int viewColumn) {
        return CellText.displayed(table, modelRow, viewColumn);
    }
}
