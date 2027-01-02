package mz.multicore.erp.gui;

import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

/**
 * Cart buttons on the left and "Finalizar Venda" on the rest of the row. When the cart is too narrow for both, the
 * sale button gets a row of its own, full width: it used to be squeezed down to nothing on a small window.
 */
final class PosActionRowLayout implements LayoutManager {

    static final int GAP = 8;

    static JPanel panel() {
        JPanel row = new JPanel(new PosActionRowLayout());
        row.setOpaque(false);
        row.addComponentListener(new ComponentAdapter() {
            private boolean stacked;

            /** The height depends on the width, known only now: ask for another pass when the arrangement changed. */
            @Override
            public void componentResized(ComponentEvent e) {
                boolean now = stacked(row);
                if (now != stacked) {
                    stacked = now;
                    row.revalidate();
                }
            }
        });
        return row;
    }

    static boolean stacked(Container row) {
        if (row.getComponentCount() < 2 || row.getWidth() <= 0) return false;
        Insets in = row.getInsets();
        return row.getComponent(0).getPreferredSize().width + GAP + row.getComponent(1).getPreferredSize().width
                > row.getWidth() - in.left - in.right;
    }

    @Override
    public void layoutContainer(Container row) {
        if (row.getComponentCount() < 2) return;
        Insets in = row.getInsets();
        Component actions = row.getComponent(0), main = row.getComponent(1);
        int width = row.getWidth() - in.left - in.right;
        int height = row.getHeight() - in.top - in.bottom;
        if (stacked(row)) {
            int first = Math.min(actions.getPreferredSize().height, Math.max(0, height - GAP) / 2);
            actions.setBounds(in.left, in.top, width, first);
            main.setBounds(in.left, in.top + first + GAP, width, height - first - GAP);
            return;
        }
        int left = actions.getPreferredSize().width;
        actions.setBounds(in.left, in.top, left, height);
        main.setBounds(in.left + left + GAP, in.top, width - left - GAP, height);
    }

    @Override
    public Dimension preferredLayoutSize(Container row) {
        Insets in = row.getInsets();
        int width = 0, tallest = 0, sum = 0;
        for (Component c : row.getComponents()) {
            Dimension d = c.getPreferredSize();
            width += d.width + (width > 0 ? GAP : 0);
            tallest = Math.max(tallest, d.height);
            sum += d.height + (sum > 0 ? GAP : 0);
        }
        return new Dimension(width + in.left + in.right, (stacked(row) ? sum : tallest) + in.top + in.bottom);
    }

    @Override public Dimension minimumLayoutSize(Container row) { return new Dimension(0, preferredLayoutSize(row).height); }
    @Override public void addLayoutComponent(String name, Component c) { }
    @Override public void removeLayoutComponent(Component c) { }
}
