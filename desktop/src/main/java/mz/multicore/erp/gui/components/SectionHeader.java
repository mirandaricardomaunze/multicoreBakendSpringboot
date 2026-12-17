package mz.multicore.erp.gui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Reusable section header, Multicore style.
 * Bold 13 px title + optional icon on the left + subtle separator line at the bottom.
 * Replaces the loose {@code JLabel}s at the top of each panel section.
 *
 * <p>Usage:</p>
 * <pre>
 *   panel.add(new SectionHeader("Faturas Emitidas", "fas-file-invoice"));
 * </pre>
 */
public class SectionHeader extends JPanel {

    /**
     * @param title    header text
     * @param iconCode Ikonli code (e.g. {@code "fas-file-invoice"}); {@code null} for no icon
     */
    public SectionHeader(String title, String iconCode) {
        setLayout(new FlowLayout(FlowLayout.LEFT, 6, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 0, Spacing.XS, 0));

        if (iconCode != null && !iconCode.isBlank()) {
            JLabel icon = new JLabel(UIHelper.icon(iconCode, 14, UIHelper.ACCENT));
            add(icon);
        }

        JLabel label = new JLabel(title);
        label.setFont(Typography.EMPHASIS_BOLD);
        label.setForeground(UIHelper.TEXT_LIGHT);
        add(label);
    }

    /** Sem ícone. */
    public SectionHeader(String title) {
        this(title, null);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        // Subtle separator line at the bottom of the component
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setColor(UIHelper.GRID);
            g2.fillRect(0, getHeight() - 1, getWidth(), 1);
        } finally {
            g2.dispose();
        }
    }
}
