package mz.multicore.erp.gui.components;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.Window;

/**
 * Content of a {@link ModernFormDialog} inside its scroll.
 *
 * <p>Follows the dialog's width, so nothing is cut on the right. When the content has a table that can shrink, it
 * follows the height too: the table scrolls inside itself and its pager stays in view. Before (found 2027-01-02) every
 * dialog with a table had a second scroll around it, which hid the pager and the last buttons.</p>
 */
final class DialogContentPanel extends JPanel implements Scrollable {

    /** Header plus about three rows: below this the dialog scrolls as a whole. */
    static final int MIN_TABLE_HEIGHT = 170;

    DialogContentPanel(JComponent content) {
        super(new BorderLayout());
        setOpaque(false);
        add(content, BorderLayout.CENTER);
    }

    /** Height the content may lose without hiding anything: what its table has above the minimum. */
    static int shrinkableHeight(Component root) {
        if (root instanceof JScrollPane scroll) {
            boolean table = scroll.getViewport() != null && scroll.getViewport().getView() instanceof JTable;
            return table ? Math.max(0, scroll.getPreferredSize().height - MIN_TABLE_HEIGHT) : 0;
        }
        // Only the centre of a BorderLayout gives up height; other layouts would squash the fields around the table.
        if (root instanceof Container container && container.getLayout() instanceof BorderLayout layout) {
            Component centre = layout.getLayoutComponent(BorderLayout.CENTER);
            return centre == null ? 0 : shrinkableHeight(centre);
        }
        return 0;
    }

    /**
     * Height at which every field shows. Dialogs asked for a fixed height smaller than their own form and hid the last
     * fields behind a scroll with the screen half empty (2027-01-02). A table scrolls by itself, so it does not count.
     */
    static int neededHeight(Window dialog) {
        DialogContentPanel body = dialogBody(dialog);
        if (body != null) return dialog.getPreferredSize().height - shrinkableHeight(body);
        return containsTable(dialog) ? 0 : dialog.getPreferredSize().height;
    }

    private static DialogContentPanel dialogBody(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof DialogContentPanel body) return body;
            if (child instanceof Container nested) {
                DialogContentPanel body = dialogBody(nested);
                if (body != null) return body;
            }
        }
        return null;
    }

    private static boolean containsTable(Container root) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTable || child instanceof Container nested && containsTable(nested)) return true;
        }
        return false;
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
    }

    /**
     * Below the minimum width the fields of a plain form would collapse, so there the content keeps its own width.
     * With a table it always follows: one long customer name made the whole dialog wider than its window.
     */
    @Override public boolean getScrollableTracksViewportWidth() {
        return getParent() instanceof JViewport viewport
                && (viewport.getWidth() >= getMinimumSize().width || shrinkableHeight(this) > 0);
    }

    @Override public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport viewport
                && viewport.getHeight() >= getPreferredSize().height - shrinkableHeight(this);
    }
}
