package mz.multicore.erp.gui.components;

import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import java.awt.FontMetrics;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.beans.PropertyChangeListener;

/**
 * Canonical, DRY support for horizontal scrolling in tables with many columns in the Multicore ERP.
 *
 * <p><b>Problem solved:</b> By default, Swing forces tables to fit the window width
 * ({@code AUTO_RESIZE_SUBSEQUENT_COLUMNS}), squeezing all columns until texts,
 * numbers and headers are truncated in dense tables (6+ columns) with no horizontal scrolling.
 *
 * <p><b>Adaptive behaviour:</b>
 * <ul>
 *   <li>If the table has many columns (≥ 6) or the sum of preferred widths exceeds the viewport:
 *       enables {@link JTable#AUTO_RESIZE_OFF} and provides ergonomic horizontal scrolling.</li>
 *   <li>If the viewport is wide enough to hold all columns with room to spare:
 *       enables {@link JTable#AUTO_RESIZE_SUBSEQUENT_COLUMNS} to fill 100% of the width with no empty gaps.</li>
 *   <li>Installed centrally by {@link UIHelper#styleTable(JTable)} and {@link UIHelper#styleScrollPane(JScrollPane)},
 *       ensuring strict DRY across the whole system.</li>
 * </ul>
 */
public final class TableHorizontalScrollSupport {

    public static final String DISABLED_KEY = "tableHorizontalScroll.disabled";
    public static final String INSTALLED_KEY = "tableHorizontalScroll.installed";
    public static final int MANY_COLUMNS_THRESHOLD = 6;

    private TableHorizontalScrollSupport() {}

    /**
     * Instala o suporte de rolagem horizontal inteligente na tabela.
     */
    public static void install(JTable table) {
        if (table == null || Boolean.TRUE.equals(table.getClientProperty(INSTALLED_KEY))) {
            return;
        }
        table.putClientProperty(INSTALLED_KEY, Boolean.TRUE);

        HierarchyListener hierarchyListener = e -> {
            if ((e.getChangeFlags() & (HierarchyEvent.PARENT_CHANGED | HierarchyEvent.SHOWING_CHANGED)) != 0) {
                wireScrollPane(table);
            }
        };
        table.addHierarchyListener(hierarchyListener);

        PropertyChangeListener propListener = evt -> {
            String prop = evt.getPropertyName();
            if ("model".equals(prop) || "columnModel".equals(prop)) {
                SwingUtilities.invokeLater(() -> update(table));
            }
        };
        table.addPropertyChangeListener(propListener);
        table.getModel().addTableModelListener(e -> SwingUtilities.invokeLater(
                () -> SwingUtilities.invokeLater(() -> update(table))));

        wireScrollPane(table);
    }

    /**
     * Installs smart horizontal scroll support on the table's scroll pane.
     */
    public static void install(JScrollPane scroll) {
        if (scroll == null) return;
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        if (!(scroll.getHorizontalScrollBar().getUI() instanceof SlimScrollBarUI)) {
            scroll.getHorizontalScrollBar().setUI(new SlimScrollBarUI());
            scroll.getHorizontalScrollBar().setOpaque(false);
        }
        if (scroll.getViewport() != null && scroll.getViewport().getView() instanceof JTable table) {
            install(table);
            wireScrollPane(table);
        }
    }

    private static void wireScrollPane(JTable table) {
        if (Boolean.TRUE.equals(table.getClientProperty(DISABLED_KEY))) return;
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, table);
        if (sp == null) return;

        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        if (!(sp.getHorizontalScrollBar().getUI() instanceof SlimScrollBarUI)) {
            sp.getHorizontalScrollBar().setUI(new SlimScrollBarUI());
            sp.getHorizontalScrollBar().setOpaque(false);
        }

        JViewport viewport = sp.getViewport();
        if (viewport != null && !Boolean.TRUE.equals(viewport.getClientProperty("horizontalScrollSupport.wired"))) {
            viewport.putClientProperty("horizontalScrollSupport.wired", Boolean.TRUE);
            viewport.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    update(table);
                }
            });
        }

        update(table);
    }

    /**
     * Recalcula e atualiza o modo de redimensionamento e scroll horizontal da tabela.
     */
    public static void update(JTable table) {
        if (table == null || Boolean.TRUE.equals(table.getClientProperty(DISABLED_KEY))) return;

        int colCount = table.getColumnCount();
        if (colCount == 0) return;

        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, table);
        int viewportWidth = 0;
        if (sp != null && sp.getViewport() != null) {
            viewportWidth = sp.getViewport().getWidth();
        }

        calibrateColumnWidths(table);
        TableColumnFit.fit(table);

        // Free text shrinks to its minimum before a horizontal bar appears.
        int totalPreferredWidth = calculateTotalMinimumWidth(table);

        boolean manyColumns = colCount >= MANY_COLUMNS_THRESHOLD;
        boolean exceedsViewport = viewportWidth > 0 && totalPreferredWidth > viewportWidth;

        if (viewportWidth <= 0 && manyColumns) {
            if (table.getAutoResizeMode() != JTable.AUTO_RESIZE_OFF) {
                table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            }
            return;
        }

        if (manyColumns || exceedsViewport) {
            if (viewportWidth > 0 && totalPreferredWidth <= viewportWidth) {
                // It fits with room to spare in the window: expand uniformly so no empty space is left over
                if (table.getAutoResizeMode() != JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS) {
                    table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
                }
            } else {
                // It does not fit or exceeds the viewport: fix AUTO_RESIZE_OFF to allow clean horizontal scrolling
                if (table.getAutoResizeMode() != JTable.AUTO_RESIZE_OFF) {
                    table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
                }
                restorePreferredWidths(table);
            }
        } else {
            // Few columns that fit in the viewport: default mode
            if (table.getAutoResizeMode() != JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS) {
                table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
            }
        }
    }

    /**
     * Garante que todas as colunas tenham piso mínimo adequado e larguras preferidas seguras.
     */
    public static void calibrateColumnWidths(JTable table) {
        if (table == null || table.getTableHeader() == null) return;
        FontMetrics metrics = table.getTableHeader().getFontMetrics(table.getTableHeader().getFont());
        TableColumnModel colModel = table.getColumnModel();
        int count = colModel.getColumnCount();

        for (int i = 0; i < count; i++) {
            TableColumn col = colModel.getColumn(i);
            Object headerValue = col.getHeaderValue();
            String title = headerValue != null ? headerValue.toString() : "";
            int neededHeader = metrics != null ? metrics.stringWidth(title) + 26 : 75;

            int minSafe = Math.max(neededHeader, 65);

            if (col.getMaxWidth() == 0) continue;
            if (col.getMinWidth() < minSafe) {
                col.setMinWidth(minSafe);
            }
            if (col.getPreferredWidth() < minSafe) {
                col.setPreferredWidth(minSafe);
            }
        }
    }

    private static void restorePreferredWidths(JTable table) {
        TableColumnModel colModel = table.getColumnModel();
        int count = colModel.getColumnCount();
        for (int i = 0; i < count; i++) {
            TableColumn col = colModel.getColumn(i);
            if (col.getPreferredWidth() < col.getMinWidth()) {
                col.setPreferredWidth(col.getMinWidth());
            }
        }
    }

    private static int calculateTotalMinimumWidth(JTable table) {
        TableColumnModel colModel = table.getColumnModel();
        int total = 0;
        for (int i = 0; i < colModel.getColumnCount(); i++) {
            total += colModel.getColumn(i).getMinWidth();
        }
        return total;
    }

    /**
     * Calculates the sum of the columns' preferred widths.
     */
    public static int calculateTotalPreferredWidth(JTable table) {
        if (table == null) return 0;
        TableColumnModel colModel = table.getColumnModel();
        int total = 0;
        for (int i = 0; i < colModel.getColumnCount(); i++) {
            total += colModel.getColumn(i).getPreferredWidth();
        }
        return total;
    }
}
