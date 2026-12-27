package mz.multicore.erp.gui.sector;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.UIHelper;

import javax.swing.*;
import javax.swing.table.TableColumn;
import java.util.ArrayList;
import java.util.List;

/**
 * The sector modules are read-only for a seller (decision 2026-12-26): the server refuses every write
 * (SellerWritePolicy) and sends no purchase cost. This hides the write buttons and the cost columns, so a seller
 * is not offered what would only end in "Sem permissão". It governs pixels only; the server decides.
 */
public final class SellerReadOnly {

    private SellerReadOnly() {
    }

    public static boolean active() {
        return !SignedInUser.canChangeRecords();
    }

    /** Hides the given write actions from a seller. */
    public static void hide(JComponent... actions) {
        if (!active()) return;
        for (JComponent action : actions) {
            if (action != null) action.setVisible(false);
        }
    }

    /**
     * Removes the given columns (by model index) from a seller's view; the model keeps them, so code reading rows
     * by model index is unaffected. Call after the renderers are installed.
     */
    public static void hideColumns(JTable table, int... modelIndexes) {
        if (!active()) return;
        List<TableColumn> drop = new ArrayList<>();
        for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            for (int index : modelIndexes) {
                if (column.getModelIndex() == index) drop.add(column);
            }
        }
        drop.forEach(table::removeColumn);
    }

    /** Drops the named cost indicators from a seller's module page; setIndicator ignores unknown titles. */
    public static String[][] withoutIndicators(String[][] kpis, String... titles) {
        if (!active()) return kpis;
        List<String> drop = List.of(titles);
        return java.util.Arrays.stream(kpis).filter(k -> !drop.contains(k[0])).toArray(String[][]::new);
    }

    /** A short note shown instead of the write actions. */
    public static JLabel note() {
        JLabel label = new JLabel("Consulta: o seu perfil não altera dados neste módulo.");
        label.setForeground(UIHelper.TEXT_MUTED);
        label.setVisible(active());
        return label;
    }
}
