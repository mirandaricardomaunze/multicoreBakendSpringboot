package mz.multicore.erp.gui.components;

import javax.swing.*;
import java.awt.*;

/**
 * Wraps a form-like tab in a vertical-only scroll: the content always fills the width, fills the height while it
 * fits, and scrolls once the window is shorter than it (e.g. a 720 px screen cutting off the "Gravar" button).
 */
public final class VerticalScroll {

    private VerticalScroll() {}

    public static JScrollPane of(JComponent content) {
        JPanel holder = new TrackingPanel();
        holder.add(content, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(holder, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUI(new SlimScrollBarUI());
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    /** Follows the viewport width always, and its height only while that is not below the preferred height. */
    static final class TrackingPanel extends JPanel implements Scrollable {
        TrackingPanel() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? r.height : r.width;
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && viewport.getHeight() >= getPreferredSize().height;
        }
    }
}
