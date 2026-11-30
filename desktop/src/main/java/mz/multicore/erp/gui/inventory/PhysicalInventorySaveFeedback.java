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
 * Diz a quem conta que o contado ficou gravado (SPEC-ICF §4.4): frase fixa por cima da tabela e, por baixo,
 * "Guardado" com a hora (ou "Não guardado" com a mensagem) durante alguns segundos após cada gravação.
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

    /** Frase de ajuda logo abaixo dos KPIs, por cima do card da tabela (que fica com a tabela no centro). */
    JComponent withHelpBelow(JComponent kpis) {
        return stack(kpis, help);
    }

    /** Confirmação de gravação logo por baixo da tabela, por cima da paginação. */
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
