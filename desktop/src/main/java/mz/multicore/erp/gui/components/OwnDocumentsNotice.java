package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.comercial.dto.DocumentScopeDTO;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.util.function.Supplier;

/**
 * Notice on the sales lists of whoever only sees the documents they created (docs/PERMISSOES_PROFISSIONAIS_SPEC.md
 * §7.7). The server decides and filters the lists; the screen only says so, and never filters by itself.
 */
public final class OwnDocumentsNotice extends JPanel {

    public static final String TEXT = "A mostrar só os documentos criados por si.";

    private OwnDocumentsNotice() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, Spacing.SM, 0));
        JLabel label = new JLabel(TEXT, UIHelper.icon("fas-info-circle", 14, UIHelper.ACCENT_BLUE), JLabel.LEADING);
        label.setIconTextGap(8);
        add(label, BorderLayout.CENTER);
        setVisible(false);
    }

    /** The list's top with the notice above it, shown once the server says the list holds only the user's own. */
    public static JPanel above(JComponent top, Supplier<DocumentScopeDTO> scope) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.add(loadedFrom(scope), BorderLayout.NORTH);
        panel.add(top, BorderLayout.CENTER);
        return panel;
    }

    static OwnDocumentsNotice loadedFrom(Supplier<DocumentScopeDTO> scope) {
        OwnDocumentsNotice notice = new OwnDocumentsNotice();
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                DocumentScopeDTO current = scope == null ? null : scope.get();
                return current != null && current.ownOnly();
            }

            @Override
            protected void done() {
                try {
                    notice.setVisible(get());
                } catch (Exception unavailable) {
                    notice.setVisible(false); // without an answer the list itself is still right: no notice
                }
            }
        }.execute();
        return notice;
    }
}
