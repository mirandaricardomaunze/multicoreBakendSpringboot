package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.gui.components.StatusTone;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Utility for configuring and rendering the physical count table.
 */
public final class PhysicalInventoryTableHelper {

    private PhysicalInventoryTableHelper() {}

    public static void configureTableInteractions(JPanel parent,
                                                   JTable table,
                                                   DefaultTableModel tableModel,
                                                   JTextField barcodeScanField,
                                                   JButton triggerBtn,
                                                   Supplier<InventorySessionDTO> sessionSupplier,
                                                   InventoryPhysicalCountingApiClient apiClient,
                                                   Consumer<InventorySessionDTO> onSessionUpdated,
                                                   PhysicalInventorySaveFeedback saveFeedback) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? UIHelper.BG_CARD : UIHelper.ROW_ALT);
                    if (column == 4 || column == 6) {
                        String valStr = value != null ? value.toString() : "0";
                        if (valStr.startsWith("+") || (!valStr.startsWith("-") && !valStr.equals("0") && !valStr.equals("0,00") && !valStr.equals(PhysicalInventoryFormat.HIDDEN))) {
                            c.setForeground(StatusTone.text(UIHelper.APPROVED_GREEN));
                        } else if (valStr.startsWith("-")) {
                            c.setForeground(UIHelper.REJECTED_RED);
                        } else {
                            c.setForeground(UIHelper.TEXT_LIGHT);
                        }
                    } else {
                        c.setForeground(UIHelper.TEXT_LIGHT);
                    }
                }
                return c;
            }
        };

        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }

        UIHelper.installRowDoubleClickHandler(table, modelRow -> {
            if (modelRow >= 0 && modelRow < tableModel.getRowCount()) {
                String code = String.valueOf(tableModel.getValueAt(modelRow, 0));
                if (barcodeScanField != null) {
                    barcodeScanField.setText(code);
                    barcodeScanField.requestFocusInWindow();
                }
            }
        });

        UIHelper.installRowContextMenu(table, modelRow -> {
            if (modelRow < 0 || modelRow >= tableModel.getRowCount()) return null;
            String code = String.valueOf(tableModel.getValueAt(modelRow, 0));
            JPopupMenu menu = new JPopupMenu();
            JMenuItem copyCode = new JMenuItem("Copiar Código (" + code + ")");
            copyCode.setIcon(UIHelper.icon("fas-copy", 12, UIHelper.ACCENT_BLUE));
            copyCode.addActionListener(e -> {
                StringSelection sel = new StringSelection(code);
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
                ToastManager.show(parent, FeedbackType.INFO, "Código copiado: " + code);
            });
            JMenuItem selectItem = new JMenuItem("Bipar / Contar Produto");
            selectItem.setIcon(UIHelper.icon("fas-barcode", 12, UIHelper.APPROVED_GREEN));
            selectItem.addActionListener(e -> {
                if (barcodeScanField != null) {
                    barcodeScanField.setText(code);
                    barcodeScanField.requestFocusInWindow();
                }
            });
            menu.add(copyCode);
            menu.add(selectItem);
            return menu;
        });

        new PhysicalInventoryCountEditHandler(parent, tableModel, triggerBtn, sessionSupplier, apiClient, onSessionUpdated, saveFeedback)
                .install();
    }
}
