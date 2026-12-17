package mz.multicore.erp.gui.tv;

import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Font;

/**
 * Short footer of the Executive Dashboard: shortcuts on the left, exceptions alert in the centre (only when there is one of
 * high or medium severity, {@link ExecutiveAlerts}) and sync status on the right.
 */
final class ExecutiveTvFooterBuilder {

    private ExecutiveTvFooterBuilder() {}

    static JPanel build(boolean lightMode, String syncText, boolean syncOk) {
        JPanel footer = ExecutiveTvComponents.transparent(new BorderLayout());
        footer.setBorder(new EmptyBorder(4, 22, 10, 22));
        footer.add(ExecutiveTvComponents.label("F11  ecrã inteiro     Espaço  rodízio     Esc  fechar", Font.PLAIN, 12,
                ExecutiveTvTheme.getTextFaintColor(lightMode)), BorderLayout.WEST);
        JLabel sync = ExecutiveTvComponents.label(syncText, Font.PLAIN, 12, ExecutiveTvTheme.getTextMutedColor(lightMode));
        sync.setIcon(UIHelper.icon("fas-circle", 8, syncOk ? UIHelper.APPROVED_GREEN : UIHelper.PENDING_YELLOW));
        sync.setIconTextGap(8);
        footer.add(sync, BorderLayout.EAST);
        ExecutiveAlerts.Counts counts = ExecutiveAlerts.current();
        String alert = ExecutiveAlerts.text(counts);
        if (alert != null) {
            JLabel warning = ExecutiveTvComponents.label(alert, Font.BOLD, 12, ExecutiveTvTheme.getTextLightColor(lightMode));
            warning.setIcon(UIHelper.icon("fas-exclamation-triangle", 12,
                    counts.high() > 0 ? UIHelper.REJECTED_RED : UIHelper.PENDING_YELLOW));
            warning.setIconTextGap(8);
            warning.setHorizontalAlignment(JLabel.CENTER);
            warning.getAccessibleContext().setAccessibleName(alert);
            footer.add(warning, BorderLayout.CENTER);
        }
        return footer;
    }
}
