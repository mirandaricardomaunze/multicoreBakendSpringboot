package mz.multicore.erp.gui.components;

import javax.swing.Icon;
import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;

/**
 * Cor do cartão. A faixa só tem cor num alerta com valor (vermelho, âmbar, laranja); os restantes ficam no cinzento
 * do tema (docs/KPI_FAIXA_COMPACTA_SPEC.md KFC-08). O ícone leva sempre a cor da métrica, para o painel se ler por
 * cor (KFC-09, 2026-12-05); só um alerta a zero fica neutro, para não alarmar sem motivo.
 */
final class KpiAccent {

    static final String ICON_ACCENT = "kpi.iconAccent";

    private KpiAccent() {}

    static void install(ModernPanel card, JLabel value, String iconCode, KpiCard.KpiPalette palette) {
        JLabel iconLabel = iconCode == null || iconCode.isBlank() ? null : findIcon(card);
        Runnable apply = () -> {
            boolean alert = KpiCardPalette.isAlert(palette);
            boolean alertWithValue = alert && (value == null || !isZero(value.getText()));
            Color neutral = KpiCardPalette.slatePalette(UIHelper.isLight()).accent;
            Color accent = alertWithValue ? palette.accent : neutral;
            Color iconAccent = UIHelper.isHighContrast() ? UIHelper.TEXT_LIGHT : (alert && !alertWithValue ? neutral : palette.accent);
            card.putClientProperty("kpi.accent", accent);
            card.putClientProperty(ICON_ACCENT, iconAccent);
            if (iconLabel != null) iconLabel.setIcon(UIHelper.icon(iconCode, iconLabel.getIcon().getIconHeight(), iconAccent));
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
