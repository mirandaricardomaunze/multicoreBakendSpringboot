package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/** The "Artigos" tab of the details dialog: the document's lines, formatted like every other table. */
public final class RecordDetailsTabBuilder {

    private RecordDetailsTabBuilder() {}

    public static JComponent buildDocumentLinesTable(OrderDTO order) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UIHelper.BG_DARK);
        panel.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));

        String[] cols = {"Artigo", "Lote", "Quantidade", "Embalagem", "Preço unitário", "Total"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        if (order.lines() != null) {
            for (var line : order.lines()) {
                String lote = (line.batchNumber() != null && !line.batchNumber().isBlank() && !line.batchNumber().startsWith("LEGACY"))
                        ? line.batchNumber() : "—";
                String emb = line.unitsPerBox() > 1 ? line.unitsPerBox() + " un/cx" : "Unidade";
                model.addRow(new Object[]{
                        line.productName(),
                        lote,
                        DisplayNumbers.qty(line.quantity()) + " un",
                        emb,
                        UIHelper.formatMzn(line.unitPrice()),
                        UIHelper.formatMzn(line.lineTotal())
                });
            }
        }

        JTable table = new JTable(model);
        table.putClientProperty(ClientTablePagination.DISABLED, Boolean.TRUE);
        UIHelper.styleTable(table);
        UIHelper.ensureHeadersFit(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(280);

        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }
}
