package mz.multicore.erp.gui.tv;

import mz.multicore.erp.gui.components.UIHelper;

import java.awt.Color;

/**
 * Status of a sales goal. Shared by the badge, the bar and the numbers of the TV dashboard,
 * so that the same percentage always has the same colour and the same text.
 */
public enum GoalStatus {
    NO_GOAL("SEM META"),
    ALERT("ALERTA"),
    WARNING("ATENÇÃO"),
    ON_TRACK("NO RITMO"),
    ACHIEVED("META SUPERADA");

    private final String label;

    GoalStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Business rule: &lt;50% alert, 50–79.9% attention, 80–99.9% on pace, ≥100% exceeded. */
    public static GoalStatus of(boolean hasGoal, double pct) {
        if (!hasGoal) return NO_GOAL;
        if (pct >= 100.0) return ACHIEVED;
        if (pct >= 80.0) return ON_TRACK;
        if (pct >= 50.0) return WARNING;
        return ALERT;
    }

    public Color color(boolean lightMode) {
        return switch (this) {
            case ACHIEVED -> UIHelper.APPROVED_GREEN;
            case ON_TRACK -> UIHelper.ACCENT_BLUE;
            case WARNING -> UIHelper.PENDING_YELLOW;
            case ALERT -> UIHelper.REJECTED_RED;
            case NO_GOAL -> ExecutiveTvTheme.getTextMutedColor(lightMode);
        };
    }
}
