package mz.multicore.erp.gui.components;

import javax.swing.Icon;
import javax.swing.JTextField;

import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Insets;

/**
 * Search field with a **magnifier icon** and hint text drawn directly; it works in any
 * Look&Feel (the project uses the default L&F, where FlatLaf client properties do not render).
 * It is a {@link JTextField}, so it can be used as-is in filters ({@link TableFilter}).
 */
public class SearchField extends JTextField {

    private static final int ICON_SIZE = 14;
    private static final int PAD_LEFT = 26; // space reserved on the left for the magnifier

    private final Icon icon = UIHelper.icon("fas-search", ICON_SIZE, UIHelper.TEXT_MUTED);
    private final String hint;

    public SearchField(String hint) {
        this.hint = hint == null ? "" : ModernButton.stripEllipsis(hint);
        UIHelper.styleTextField(this);
        putClientProperty("JTextField.placeholderText", this.hint);
        putClientProperty("JTextField.leadingIcon", icon);
        putClientProperty("JTextField.showClearButton", Boolean.TRUE);
        if (!(javax.swing.UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf)) {
            // Pushes the text to the right of the magnifier, without replacing the border (focus keeps working).
            Insets m = getMargin();
            setMargin(new Insets(m == null ? 0 : m.top, PAD_LEFT, m == null ? 0 : m.bottom, m == null ? 8 : m.right));
        }
        setColumns(18);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (javax.swing.UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf) {
            return; // FlatLaf desenha leadingIcon, placeholderText e clearButton nativamente
        }
        int iconY = (getHeight() - icon.getIconHeight()) / 2;
        icon.paintIcon(this, g, 7, iconY);
        if (getText().isEmpty() && !hint.isEmpty()) {
            g.setColor(UIHelper.TEXT_MUTED);
            g.setFont(getFont());
            FontMetrics fm = g.getFontMetrics();
            int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
            g.drawString(hint, PAD_LEFT, ty);
        }
    }
}
