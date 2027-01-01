package mz.multicore.erp.gui.components;

import javax.swing.Icon;
import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;

/**
 * Card colour (docs/KPI_FAIXA_COMPACTA_SPEC.md KFC-08/09, owner's request 2027-01-01): the strip and the icon tile always
 * carry the metric colour, so the panel reads by colour. An alert with a value (red, amber, orange) is marked on top
 * with an outline in its colour ({@link #ALERT}); at zero it looks like any other card.
 */
final class KpiAccent {

    static final String ICON_ACCENT = "kpi.iconAccent";
    static final String ALERT = "kpi.alert";

    private KpiAccent() {}

    static void install(ModernPanel card, JLabel value, String iconCode, KpiCard.KpiPalette palette) {
        JLabel iconLabel = iconCode == null || iconCode.isBlank() ? null : findIcon(card);
        Runnable apply = () -> {
            boolean alert = KpiCardPalette.isAlert(palette);
            boolean alertWithValue = alert && (value == null || !isZero(value.getText()));
            Color iconAccent = UIHelper.isHighContrast() ? UIHelper.TEXT_LIGHT : palette.accent;
            card.putClientProperty("kpi.accent", palette.accent);
            card.putClientProperty(ALERT, alertWithValue ? Boolean.TRUE : null);
            card.putClientProperty(ICON_ACCENT, iconAccent);
            if (iconLabel != null) iconLabel.setIcon(KpiIconTile.of(iconCode, KpiIconTile.glyphSizeOf(iconLabel.getIcon()), palette.accent));
            card.repaint();
        };
        if (value != null) value.addPropertyChangeListener("text", event -> apply.run());
        apply.run();
    }

    static boolean isZero(String text) {
        return text != null && text.contains("0") && text.chars().noneMatch(c -> c >= '1' && c <= '9');
    }

    private static JLabel findIcon(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JLabel label) {
                Icon icon = label.getIcon();
                if (icon != null && (label.getText() == null || label.getText().isEmpty())) return label;
            } else if (child instanceof Container nested) {
                JLabel found = findIcon(nested);
                if (found != null) return found;
            }
        }
        return null;
    }
}
