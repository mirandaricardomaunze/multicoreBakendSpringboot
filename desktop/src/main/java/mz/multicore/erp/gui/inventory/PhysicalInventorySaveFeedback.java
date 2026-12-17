package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Tells the counter that the count was saved (SPEC-ICF §4.4): a fixed sentence above the table and, below it,
 * "Guardado" with the time (or "Não guardado" with the message) for a few seconds after each save.
 */
final class PhysicalInventorySaveFeedback {

    static final String HELP_TEXT =
            "As contagens guardam-se sozinhas. No fim, use Ciclo da Sessão › Fecho & Acerto para acertar o stock.";
    static final String SAVED = "Guardado";
    static final String NOT_SAVED = "Não guardado";
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JLabel help = new JLabel(HELP_TEXT);
    private final InlineFeedbackPanel status = new InlineFeedbackPanel();

    PhysicalInventorySaveFeedback() {
        help.setIcon(UIHelper.icon("fas-info-circle", 12, UIHelper.ACCENT_BLUE));
        help.setFont(Typography.CAPTION);
        help.setForeground(UIHelper.TEXT_MUTED);
        help.setBorder(new EmptyBorder(0, Spacing.XS, 0, 0));
    }

    /** Help sentence right below the KPIs, above the table card (which keeps the table in the centre). */
    JComponent withHelpBelow(JComponent kpis) {
        return stack(kpis, help);
    }

    /** Save confirmation right below the table, above the pagination. */
    JComponent withStatusAbove(JComponent pagination) {
        return stack(status, pagination);
    }

    private static JComponent stack(JComponent top, JComponent bottom) {
        JPanel stacked = new JPanel(new BorderLayout(0, Spacing.XS));
        stacked.setOpaque(false);
        stacked.add(top, BorderLayout.NORTH);
        stacked.add(bottom, BorderLayout.SOUTH);
        return stacked;
    }

    void saved(String what) {
        status.show(FeedbackType.SUCCESS, SAVED, what + " · às " + LocalTime.now().format(HOUR), null, null);
    }

    void failed(String message) {
        status.show(FeedbackType.ERROR, NOT_SAVED, message, null, null);
    }
}
