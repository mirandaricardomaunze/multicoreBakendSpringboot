package mz.multicore.erp.gui.components;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/** Filters always on a single row: if they do not fit, searches and selectors shrink instead of leaving the window. */
final class SingleRowFilterLayout extends FlowLayout {

    private static final int MIN_FLEXIBLE_WIDTH = 90;

    SingleRowFilterLayout() {
        super(LEFT, 8, 0);
    }

    @Override
    public void layoutContainer(Container target) {
        synchronized (target.getTreeLock()) {
            List<Component> visible = new ArrayList<>();
            for (Component component : target.getComponents()) {
                if (component.isVisible()) visible.add(component);
            }
            int[] preferred = visible.stream().mapToInt(SingleRowFilterLayout::naturalWidth).toArray();
            boolean[] flexible = new boolean[preferred.length];
            boolean[] redundant = new boolean[preferred.length];
            for (int i = 0; i < flexible.length; i++) {
                flexible[i] = isFlexible(visible.get(i));
                redundant[i] = visible.get(i) instanceof JLabel && i + 1 < flexible.length
                        && visible.get(i + 1) instanceof JComboBox<?>;
            }

            Insets insets = target.getInsets();
            int[] widths = fit(preferred, flexible, redundant, target.getWidth() - insets.left - insets.right, getHgap());
            int rowHeight = target.getHeight() - (insets.top + insets.bottom);
            int x = insets.left;
            for (int i = 0; i < widths.length; i++) {
                Dimension size = visible.get(i).getPreferredSize();
                visible.get(i).setBounds(x, insets.top + Math.max(0, (rowHeight - size.height) / 2), widths[i], size.height);
                if (widths[i] > 0) x += widths[i] + getHgap();
            }
        }
    }

    /** Combo boxes are at least as wide as their longest option, capped so a long product list stays sane. */
    static final int MAX_COMBO_WIDTH = 260;

    /** Widest a search field grows to show its whole hint. */
    static final int MAX_SEARCH_WIDTH = 300;

    /** Room for the leading magnifier, the clear button and the field insets. */
    private static final int SEARCH_CHROME_WIDTH = 64;

    /**
     * Width a filter wants. Many screens fix a combo at 120–145 px, which cut "Todos os negócios";
     * the combo's own UI knows the width of its longest option, so that wins up to {@link #MAX_COMBO_WIDTH}.
     */
    static int naturalWidth(Component component) {
        int width = component.getPreferredSize().width;
        if (component instanceof JComboBox<?> combo && combo.getUI() != null) {
            int content = combo.getUI().getPreferredSize(combo).width;
            width = Math.max(width, Math.min(content, MAX_COMBO_WIDTH));
        }
        // A search field is as wide as its hint ("Nº guia, encomenda, cliente ou motorista…"), up to a cap; screens fixed
        // it at 160–220 px and the hint ended in "ou …" on twelve screens (gallery review, 2026-12-05). When the row is
        // short, fit() still shrinks it.
        if (component instanceof JTextField field
                && field.getClientProperty("JTextField.placeholderText") instanceof String hint && !hint.isBlank()) {
            int hintWidth = field.getFontMetrics(field.getFont()).stringWidth(hint) + SEARCH_CHROME_WIDTH;
            width = Math.max(width, Math.min(hintWidth, MAX_SEARCH_WIDTH));
        }
        return width;
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        synchronized (target.getTreeLock()) {
            int width = 0, height = 0, count = 0;
            for (Component component : target.getComponents()) {
                if (!component.isVisible()) continue;
                width += naturalWidth(component);
                height = Math.max(height, component.getPreferredSize().height);
                count++;
            }
            Insets insets = target.getInsets();
            return new Dimension(width + Math.max(0, count - 1) * getHgap() + insets.left + insets.right,
                    height + insets.top + insets.bottom);
        }
    }

    /** Dates are left out: once cut off, they can no longer be read. */
    private static boolean isFlexible(Component component) {
        return component instanceof JComboBox<?>
                || (component instanceof JTextField && !(component instanceof DateField));
    }

    /** With no space, the selector's label goes first: "Todos os artigos" already says what it filters. */
    static int[] fit(int[] preferred, boolean[] flexible, boolean[] redundant, int available, int gap) {
        int[] widths = preferred.clone();
        int overflow = gap * Math.max(0, widths.length - 1) - available;
        for (int width : widths) overflow += width;
        for (int i = 0; i < widths.length && overflow > 0; i++) {
            if (!redundant[i]) continue;
            overflow -= widths[i] + gap;
            widths[i] = 0;
        }
        while (overflow > 0) {
            int shrinkable = 0;
            for (int i = 0; i < widths.length; i++) {
                if (flexible[i] && widths[i] > MIN_FLEXIBLE_WIDTH) shrinkable++;
            }
            if (shrinkable == 0) break;
            int share = Math.max(1, overflow / shrinkable);
            for (int i = 0; i < widths.length && overflow > 0; i++) {
                if (!flexible[i] || widths[i] <= MIN_FLEXIBLE_WIDTH) continue;
                int cut = Math.min(Math.min(share, overflow), widths[i] - MIN_FLEXIBLE_WIDTH);
                widths[i] -= cut;
                overflow -= cut;
            }
        }
        return widths;
    }
}
