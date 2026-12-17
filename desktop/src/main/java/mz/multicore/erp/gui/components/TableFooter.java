package mz.multicore.erp.gui.components;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.TableModel;

import java.awt.Font;
import java.math.BigDecimal;
import java.util.Set;

/**
 * List table footer: shows the <b>count of visible rows</b> and, when the table has
 * a monetary value column (Total/Valor/Em Dívida/...), the <b>sum</b>. It follows the filter
 * (RowSorter) and model changes. A single source of truth for the "N registo(s) · Total: X MT" below
 * the tables, instead of each panel calculating its own.
 */
public final class TableFooter {

    private TableFooter() {}

    /** Headers that represent a value to be summed (avoids summing "Preço"/"IVA%", which makes no sense). */
    private static final Set<String> MONEY_COLUMNS = Set.of(
            "total", "valor", "em dívida", "em divida", "montante", "saldo", "subtotal", "mensalidade");

    /** Instala e devolve o rótulo de rodapé (soma a 1ª coluna monetária detectada, se houver). */
    public static JLabel install(JTable table) {
        return install(table, detectMoneyColumn(table));
    }

    /** As above, but summing the given column (index), or {@code -1} for count only. */
    public static JLabel install(JTable table, int moneyColumn) {
        JLabel label = new JLabel(" ");
        label.setForeground(UIHelper.TEXT_MUTED);
        label.setFont(Typography.BODY);
        label.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIHelper.GRID),
                new EmptyBorder(Spacing.XS, Spacing.XS, 0, Spacing.XS)));

        // The update is DEFERRED (invokeLater, coalesced): model/sorter events fire
        // during the table mutation (e.g. setRowCount(0) + addRow), before the RowSorter reprocesses
        // (e.g. reading getValueAt there would see an inconsistent state). Running at the end of the EDT cycle avoids the race.
        boolean[] pending = {false};
        Runnable update = () -> {
            if (pending[0]) return;
            pending[0] = true;
            javax.swing.SwingUtilities.invokeLater(() -> {
                pending[0] = false;
                label.setText(render(table, moneyColumn));
            });
        };
        table.getModel().addTableModelListener(e -> update.run());
        table.addPropertyChangeListener("model", e -> {
            if (e.getNewValue() instanceof TableModel m) m.addTableModelListener(ev -> update.run());
            update.run();
        });
        if (table.getRowSorter() != null) {
            table.getRowSorter().addRowSorterListener(e -> update.run());
        }
        table.addPropertyChangeListener("rowSorter", e -> {
            if (table.getRowSorter() != null) table.getRowSorter().addRowSorterListener(ev -> update.run());
            update.run();
        });
        update.run();
        return label;
    }

    private static int detectMoneyColumn(JTable table) {
        TableModel m = table.getModel();
        for (int c = 0; c < m.getColumnCount(); c++) {
            String name = m.getColumnName(c);
            if (name != null && MONEY_COLUMNS.contains(name.trim().toLowerCase())) return c;
        }
        return -1;
    }

    private static String render(JTable table, int moneyColumn) {
        int rows = table.getRowCount(); // linhas visíveis (após filtro)
        String count = rows + (rows == 1 ? " registo" : " registos");
        if (moneyColumn < 0 || moneyColumn >= table.getColumnCount()) {
            return count;
        }
        BigDecimal sum = BigDecimal.ZERO;
        boolean any = false;
        try {
            for (int r = 0; r < rows && r < table.getRowCount(); r++) {
                BigDecimal n = parseMoney(String.valueOf(table.getValueAt(r, moneyColumn)));
                if (n != null) { sum = sum.add(n); any = true; }
            }
        } catch (RuntimeException ex) {
            return count; // transient table state: recalculated on the next update
        }
        return any ? count + " · Total: " + String.format("%,.2f MT", sum) : count;
    }

    /** Extrai um valor monetário de um texto formatado ("1.234,56 MT"), tolerando moeda/agrupamento. */
    static BigDecimal parseMoney(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replaceAll("(?i)\\s*(MT|MZN|MTn|€|\\$)\\s*$", "").trim();
        if (s.isEmpty() || "null".equals(s)) return null;
        try {
            return new BigDecimal(MoneyField.normalize(s));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
