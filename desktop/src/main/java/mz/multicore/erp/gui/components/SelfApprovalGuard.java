package mz.multicore.erp.gui.components;

import mz.multicore.erp.desktop.session.SignedInUser;

import javax.swing.AbstractButton;
import javax.swing.JTable;
import java.util.function.IntFunction;

/**
 * Draws approve and reject actions disabled, with the reason as tooltip, for whoever created the document
 * (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.6). Pixels only; the server enforces the rule.
 */
public final class SelfApprovalGuard {

    private static final String ORIGINAL_TOOLTIP = "selfApprovalGuard.originalTooltip";

    private SelfApprovalGuard() {
    }

    /**
     * Keeps the decisions in step with the selected row.
     *
     * @param creatorAt creator of the document at a model row, or null when it no longer awaits a decision
     */
    public static void bind(JTable table, IntFunction<String> creatorAt, AbstractButton... decisions) {
        table.getSelectionModel().addListSelectionListener(event -> {
            int row = TableFilter.selectedModelRow(table);
            String creator = row < 0 ? null : creatorAt.apply(row);
            for (AbstractButton decision : decisions) apply(decision, true, creator);
        });
    }

    /** Enables the decision when it is available and the signed-in user did not create the document. */
    public static void apply(AbstractButton decision, boolean available, String creator) {
        String reason = SignedInUser.selfApprovalReason(creator);
        decision.setEnabled(available && reason == null);
        showReason(decision, reason);
    }

    private static void showReason(AbstractButton decision, String reason) {
        boolean showing = decision.getClientProperty(ORIGINAL_TOOLTIP) != null;
        if (reason != null && !showing) {
            String original = decision.getToolTipText();
            decision.putClientProperty(ORIGINAL_TOOLTIP, original == null ? "" : original);
            decision.setToolTipText(reason);
        } else if (reason == null && showing) {
            String original = (String) decision.getClientProperty(ORIGINAL_TOOLTIP);
            decision.setToolTipText(original.isEmpty() ? null : original);
            decision.putClientProperty(ORIGINAL_TOOLTIP, null);
        }
    }
}
