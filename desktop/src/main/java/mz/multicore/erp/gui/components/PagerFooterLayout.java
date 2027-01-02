package mz.multicore.erp.gui.components;

import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Insets;

/**
 * Footer of a paged table: size on the left, "Página X de Y" in the middle, arrows on the right.
 *
 * <p>A plain {@link BorderLayout} drew the arrows over "0 registos" when the table sat in a narrow card (barcode
 * collector, 2027-01-02). Here the least important pieces leave first, and come back when there is room.</p>
 */
final class PagerFooterLayout extends BorderLayout {

    private static final int GAP = 6;
    private final transient Component[] optional;

    /** @param optional pieces that may be hidden, the first to leave first */
    PagerFooterLayout(Component... optional) {
        super(0, 0);
        this.optional = optional;
    }

    @Override
    public void layoutContainer(Container footer) {
        Insets insets = footer.getInsets();
        int available = footer.getWidth() - insets.left - insets.right;
        if (available > 0) {
            int needed = neededWidth(footer);
            for (Component piece : optional) {
                boolean fits = needed <= available;
                // Only on a real change: each change asks for another layout, and toggling every time would never end.
                if (piece.isVisible() != fits) piece.setVisible(fits);
                if (!fits) needed -= piece.getPreferredSize().width + GAP;
            }
        }
        super.layoutContainer(footer);
    }

    /** Width with every piece showing, whether or not it shows now. */
    private static int neededWidth(Container container) {
        int needed = 0;
        for (Component piece : container.getComponents()) {
            boolean group = piece instanceof JPanel;
            needed += group ? neededWidth((Container) piece) : piece.getPreferredSize().width + GAP;
        }
        return needed;
    }
}
