package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.PrintApiClient;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;
import mz.multicore.erp.modules.printing.dto.TableExportRequest;

import java.awt.Color;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Footer of the details dialog: "Copiar" puts a clean text version on the clipboard and "Exportar PDF" prints the
 * record with the company header, history included. It replaced developer formats and a text-terminal preview
 * (docs/DETALHES_REGISTO_SPEC.md DR-07, DR-08).
 */
public final class RecordDetailsExporter {

    private RecordDetailsExporter() {}

    /** The record as plain text: title, the line under it, then one "Campo: valor" per line and the history. */
    public static String plainText(String title, String subtitle, List<RecordDetailsDialog.PropertyItem> properties,
                                   List<AuditLogDTO> history) {
        StringBuilder sb = new StringBuilder(title);
        if (subtitle != null && !subtitle.isBlank()) sb.append('\n').append(subtitle);
        sb.append("\n\n");
        for (RecordDetailsDialog.PropertyItem item : properties) {
            sb.append(item.label()).append(": ").append(item.value()).append('\n');
        }
        if (history != null && !history.isEmpty()) {
            sb.append("\nHistórico\n");
            for (List<String> event : historyRows(history)) sb.append(event.get(0)).append(" — ").append(event.get(1)).append('\n');
        }
        return sb.toString().trim();
    }

    /** Two columns for the PDF: the fields, then a "Histórico" heading row and one row per event. */
    static TableExportRequest pdfRequest(String title, List<RecordDetailsDialog.PropertyItem> properties,
                                         List<AuditLogDTO> history) {
        List<List<String>> rows = new ArrayList<>();
        for (RecordDetailsDialog.PropertyItem item : properties) rows.add(List.of(item.label(), item.value()));
        if (history != null && !history.isEmpty()) {
            rows.add(List.of("Histórico", ""));
            rows.addAll(historyRows(history));
        }
        return new TableExportRequest(title, List.of("Campo", "Valor"), rows);
    }

    private static List<List<String>> historyRows(List<AuditLogDTO> history) {
        List<List<String>> rows = new ArrayList<>();
        for (AuditLogDTO e : history) {
            String when = e.eventTime() == null ? "—" : e.eventTime().format(RecordHistoryTab.WHEN);
            String what = AuditActionLabels.label(e.action()) + " por " + e.username()
                    + (e.details() == null || e.details().isBlank() ? "" : ": " + e.details());
            rows.add(List.of(when, what));
        }
        return rows;
    }

    public static void copyToClipboard(String content) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(content), null);
        } catch (Exception ignored) {
            // No clipboard (headless or locked by another program): nothing useful to tell the user.
        }
    }

    public static String sanitizeFileName(String name) {
        if (name == null) return "ficha";
        return name.replaceAll("[^a-zA-Z0-9.-]", "_");
    }

    public static void setupFooterActions(ExecutiveDetailDialog dialog, String title, String subtitle,
                                          List<RecordDetailsDialog.PropertyItem> properties,
                                          AtomicReference<List<AuditLogDTO>> history) {
        ModernButton copyBtn = UIHelper.createSecondaryButton("Copiar");
        copyBtn.setIcon(UIHelper.icon("fas-copy", 13));
        copyBtn.setToolTipText("Copiar os dados para colar numa mensagem ou email");
        copyBtn.addActionListener(e -> {
            copyToClipboard(plainText(title, subtitle, properties, history.get()));
            ToastManager.success(dialog.getDialog(), "Dados copiados.");
        });
        dialog.addLeftAction(copyBtn);

        ModernButton closeBtn = UIHelper.createSecondaryButton("Fechar");
        closeBtn.setIcon(UIHelper.icon("fas-times", 14));
        closeBtn.addActionListener(e -> dialog.dispose());
        dialog.addRightAction(closeBtn);

        ModernButton pdfBtn = ButtonStyles.main(UIHelper.createSuccessButton("Exportar PDF"));
        pdfBtn.setIcon(UIHelper.icon("fas-file-pdf", 14, Color.WHITE));
        pdfBtn.addActionListener(e -> exportPdf(dialog, title, properties, history.get()));
        dialog.addRightAction(pdfBtn);
    }

    private static void exportPdf(ExecutiveDetailDialog dialog, String title,
                                  List<RecordDetailsDialog.PropertyItem> properties, List<AuditLogDTO> history) {
        PrintApiClient print = RecordDetailsServices.print();
        if (print == null) {
            ToastManager.show(dialog.getDialog(), FeedbackType.ERROR, "Não foi possível exportar. O serviço de impressão não está disponível.");
            return;
        }
        TableExportRequest request = pdfRequest(title, properties, history);
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.runWithProgress(dialog.getDialog(), "A gerar o PDF…",
                () -> print.renderTable(companyId, request),
                pdf -> PrintPreviewDialog.show(dialog.getDialog(), pdf, "ficha-" + sanitizeFileName(title), title),
                error -> UserErrors.toast(dialog.getDialog(), "exportar", error));
    }
}
