package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewLineDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * The summary shown before "Fecho &amp; Acerto" (SPEC-ICF §5.5): what will be adjusted, what stays untouched and
 * the money involved. The close only runs after the manager confirms these numbers.
 */
final class PhysicalInventoryCloseSummary {

    static final String[] COLUMNS = {"Código", "Produto", "Esperado", "Contado", "Diferença", "Impacto (MT)"};

    private PhysicalInventoryCloseSummary() {
    }

    /** Plain-language lines of the summary, in display order. */
    static List<String> summaryLines(InventoryClosePreviewDTO preview) {
        return List.of(
                "Armazém: " + preview.warehouseName(),
                "Artigos contados: " + preview.countedLines(),
                "Artigos a acertar: " + preview.adjustLines(),
                "Artigos não contados: " + preview.uncountedLines() + " (não serão alterados)",
                "Sobras: " + PhysicalInventoryFormat.money(preview.surplusValue()),
                "Faltas: " + PhysicalInventoryFormat.money(preview.deficitValue()),
                "Variação líquida: " + PhysicalInventoryFormat.signedMoney(preview.netValue()));
    }

    static Object[] row(InventoryClosePreviewLineDTO line) {
        return new Object[]{line.productCode(), line.productName(),
                PhysicalInventoryFormat.quantity(line.expectedQuantity()),
                PhysicalInventoryFormat.quantity(line.countedQuantity()),
                PhysicalInventoryFormat.signedQuantity(line.difference()),
                PhysicalInventoryFormat.signedMoney(line.financialImpact())};
    }

    /** Shows the summary and returns true only when the manager confirms the close. */
    static boolean confirm(Component parent, InventoryClosePreviewDTO preview) {
        JPanel content = new JPanel(new BorderLayout(0, Spacing.SM));
        content.setOpaque(false);

        JPanel numbers = new JPanel(new GridLayout(0, 1, 0, 2));
        numbers.setOpaque(false);
        for (String text : summaryLines(preview)) {
            JLabel label = new JLabel(text);
            label.setFont(Typography.BODY);
            label.setForeground(UIHelper.TEXT_LIGHT);
            numbers.add(label);
        }
        content.add(numbers, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        preview.lines().forEach(line -> model.addRow(row(line)));
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        table.putClientProperty("noRowInspector", Boolean.TRUE);
        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        scroll.setPreferredSize(new Dimension(640, 260));
        scroll.setBorder(new EmptyBorder(0, 0, 0, 0));
        content.add(scroll, BorderLayout.CENTER);

        return new ModernFormDialog(SwingUtilities.getWindowAncestor(parent),
                "Fecho e Acerto — " + preview.inventoryNumber(), "fas-check-double",
                "Confirme os acertos de stock antes de fechar o inventário", content)
                .setConfirmButton("Fechar e Acertar", "fas-check").showDialog();
    }
}
