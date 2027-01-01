package mz.multicore.erp.gui.components;

import javax.swing.Box;
import java.awt.Dimension;

/** Gap below a menu entry, gone with it: otherwise a row of hidden modules leaves a hole in the menu. */
class SidebarItemSpacer extends Box.Filler {

    private static final Dimension GAP = new Dimension(0, 2);
    private static final Dimension NONE = new Dimension(0, 0);

    private final SidebarNavItem item;

    SidebarItemSpacer(SidebarNavItem item) {
        super(GAP, GAP, GAP);
        this.item = item;
    }

    @Override public Dimension getMinimumSize() { return current(); }
    @Override public Dimension getPreferredSize() { return current(); }
    @Override public Dimension getMaximumSize() { return current(); }

    private Dimension current() {
        return new Dimension(item.isVisible() ? GAP : NONE);
    }
}
