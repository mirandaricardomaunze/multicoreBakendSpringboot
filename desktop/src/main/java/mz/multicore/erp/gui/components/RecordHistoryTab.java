package mz.multicore.erp.gui.components;

import mz.multicore.erp.desktop.client.ApiClientException;
import mz.multicore.erp.desktop.client.AuditApiClient;
import mz.multicore.erp.modules.audit.dto.AuditLogDTO;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * "Histórico" of the details dialog: what really happened to the record (issued, paid, cancelled…), who did it and
 * when, read from the company's audit log by the record's reference (docs/DETALHES_REGISTO_SPEC.md, DR-04 to DR-06).
 * It replaced a tab that showed the person looking at the record, not the people who changed it.
 */
final class RecordHistoryTab {

    static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Pattern HAS_LETTER_AND_DIGIT = Pattern.compile("(?=.*\\p{L})(?=.*\\d).+");

    private RecordHistoryTab() {
    }

    /** A reference worth searching: a document number (FT-2026/2) or the name of a known client or product. */
    static String searchable(String title, boolean namedEntity) {
        String ref = title == null ? "" : title.trim();
        if (ref.length() < 3 || ref.equals("—")) return null;
        return namedEntity || HAS_LETTER_AND_DIGIT.matcher(ref).matches() ? ref : null;
    }

    /** Builds the tab and starts loading; the events found are kept in {@code loaded} for the PDF. */
    static JComponent build(String reference, AtomicReference<List<AuditLogDTO>> loaded) {
        JPanel cards = new JPanel(new CardLayout());
        cards.setOpaque(false);
        JLabel message = new JLabel("", SwingConstants.CENTER);
        message.setFont(Typography.BODY);
        message.setForeground(UIHelper.TEXT_MUTED);
        JPanel messageCard = new JPanel(new BorderLayout());
        messageCard.setOpaque(false);
        messageCard.add(message, BorderLayout.CENTER);

        DefaultTableModel model = new DefaultTableModel(new String[]{"Data", "O que aconteceu", "Por", "Descrição"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(model);
        table.putClientProperty(ClientTablePagination.DISABLED, Boolean.TRUE);
        UIHelper.styleTable(table);
        int[] widths = {130, 200, 110, 420};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        cards.add(messageCard, "message");
        cards.add(UIHelper.styledScroll(table), "table");
        ModernPanel root = new ModernPanel(12);
        root.setLayout(new BorderLayout());
        root.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));
        root.add(cards, BorderLayout.CENTER);

        AuditApiClient audit = RecordDetailsServices.audit();
        if (reference == null || audit == null) {
            show(cards, message, noHistory(null));
            return root;
        }
        show(cards, message, "A carregar o histórico…");
        new SwingWorker<List<AuditLogDTO>, Void>() {
            @Override protected List<AuditLogDTO> doInBackground() {
                return audit.getLogsMentioning(reference);
            }

            @Override protected void done() {
                try {
                    List<AuditLogDTO> events = get();
                    loaded.set(events);
                    if (events.isEmpty()) {
                        show(cards, message, noHistory(reference));
                        return;
                    }
                    for (AuditLogDTO e : events) {
                        model.addRow(new Object[]{e.eventTime() == null ? "—" : e.eventTime().format(WHEN),
                                AuditActionLabels.label(e.action()), e.username(), e.details()});
                    }
                    ((CardLayout) cards.getLayout()).show(cards, "table");
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    boolean forbidden = cause instanceof ApiClientException api && api.getStatusCode() == 403;
                    show(cards, message, forbidden ? "O seu perfil não tem acesso ao histórico de alterações."
                            : noHistory(reference));
                }
            }
        }.execute();
        return root;
    }

    /** Said both when nothing was recorded and when the history cannot be read (decision of 2026-12-06, DR-06). */
    static String noHistory(String reference) {
        return "Ainda não existe nenhum histórico para " + (reference == null ? "este registo" : reference) + ".";
    }

    private static void show(JPanel cards, JLabel message, String text) {
        message.setText(text);
        ((CardLayout) cards.getLayout()).show(cards, "message");
    }
}
