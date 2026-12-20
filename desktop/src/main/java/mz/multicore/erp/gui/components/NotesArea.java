package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import java.awt.Dimension;

/**
 * Notes field (multi-line text) identical across all forms: the style and focus border of the other
 * fields, word wrapping, and a fixed row height that does not shrink when the dialog is squeezed
 * (in a GridBagLayout a JScrollPane without a minimum size ended up reduced to a thin bar).
 */
public final class NotesArea {

    public static final int DEFAULT_ROWS = 3;

    private NotesArea() {}

    /** Notes with {@value #DEFAULT_ROWS} visible rows. */
    public static JScrollPane wrap(JTextArea area) {
        return wrap(area, DEFAULT_ROWS);
    }

    public static JScrollPane wrap(JTextArea area, int rows) {
        UIHelper.styleTextArea(area);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setRows(Math.max(1, rows));

        JScrollPane scroll = new JScrollPane(area,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder()); // the area carries the field border and its focus colour
        scroll.getViewport().setBackground(UIHelper.FIELD_BG);
        scroll.setOpaque(false);

        int height = area.getPreferredSize().height + 2;
        scroll.setPreferredSize(new Dimension(scroll.getPreferredSize().width, height));
        scroll.setMinimumSize(new Dimension(120, height));
        return scroll;
    }
}
