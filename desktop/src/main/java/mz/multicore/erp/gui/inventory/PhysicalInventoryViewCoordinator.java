package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.inventory.dto.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Coordenador de apresentação, renderização tabular, toolbar e KPIs de inventário físico. */
public final class PhysicalInventoryViewCoordinator {

    private PhysicalInventoryViewCoordinator() {}

    public static void populateTable(DefaultTableModel tableModel, InventorySessionDTO session) {
        if (tableModel == null) return;
        tableModel.setRowCount(0);
        if (session == null || session.items() == null) return;

        boolean blind = hidesSystemValues(session);
        for (InventoryItemDTO item : session.items()) {
            tableModel.addRow(new Object[]{
                    item.productCode(), item.productName(),
                    blind || item.expectedQuantity() == null ? PhysicalInventoryFormat.HIDDEN
                            : PhysicalInventoryFormat.quantity(item.expectedQuantity()),
                    PhysicalInventoryFormat.quantity(item.countedQuantity()),
                    blind ? PhysicalInventoryFormat.HIDDEN : PhysicalInventoryFormat.signedQuantity(item.difference()),
                    PhysicalInventoryFormat.money(item.unitCost()),
                    blind ? PhysicalInventoryFormat.HIDDEN : PhysicalInventoryFormat.signedMoney(item.financialImpact()),
                    item.notes() != null ? item.notes() : ""
            });
        }
    }

    public static void populatePeek(QuickPeekPanel peek, DefaultTableModel tableModel, int row) {
        if (peek == null || tableModel == null || row < 0 || row >= tableModel.getRowCount()) return;
        peek.setHeaderIcon("fas-boxes", UIHelper.ACCENT_BLUE);
        peek.setTitle(String.valueOf(tableModel.getValueAt(row, 1)));
        peek.setSubtitle("SKU: " + tableModel.getValueAt(row, 0));
        peek.setStatus(String.valueOf(tableModel.getValueAt(row, 6)), UIHelper.ACCENT_BLUE);
        peek.setItems(List.of(
                new QuickPeekPanel.PeekItem("Qtd Sistema", peek.cell(tableModel.getValueAt(row, 2), 2), false),
                new QuickPeekPanel.PeekItem("Qtd Contada", peek.cell(tableModel.getValueAt(row, 3), 3), false),
                new QuickPeekPanel.PeekItem("Divergência", peek.cell(tableModel.getValueAt(row, 4), 4), true),
                new QuickPeekPanel.PeekItem("Impacto Financeiro", peek.cell(tableModel.getValueAt(row, 6), 6), true)
        ));
    }

    public static JPanel buildToolbar(
            JComboBox<String> sessionCombo, JLabel statusLabel, JLabel countModeLabel,
            JTextField searchField, JTextField barcodeField,
            JTextField manualQty, ModernButton recordBtn, ModernButton peekBtn
    ) {
        // Uma só linha, como nos outros ecrãs: sem espaço, a pesquisa e o selector encolhem em vez de sair da janela.
        return TableFilter.bar(
                TableFilter.label("Sessão:", "fas-clipboard-list"), sessionCombo, statusLabel, countModeLabel,
                searchField, TableFilter.label("Bipar:", "fas-barcode"), barcodeField,
                TableFilter.label("Qtd:"), manualQty, recordBtn, peekBtn);
    }

    public static void updateKpiAndButtons(
            InventorySessionDTO session, JLabel total, JLabel counted, JLabel surplus, JLabel deficit,
            JLabel status, JLabel countMode, ActionMenuButton sessionMenu, ModernButton printPdf,
            JTextField barcodeField, JTextField manualQty, ModernButton recordBtn
    ) {
        if (session == null) {
            total.setText("0"); counted.setText("0"); surplus.setText("0,00 MT"); deficit.setText("0,00 MT");
            status.setText(" [Sem Sessão] "); countMode.setText("");
            enableControls(false, barcodeField, manualQty, recordBtn);
            return;
        }
        total.setText(String.valueOf(session.totalItems()));
        counted.setText(String.valueOf(session.itemsCounted()));
        boolean hidden = hidesSystemValues(session);
        surplus.setText(hidden ? PhysicalInventoryFormat.HIDDEN : PhysicalInventoryFormat.kpiMoney(session.totalSurplusValue()));
        deficit.setText(hidden ? PhysicalInventoryFormat.HIDDEN : PhysicalInventoryFormat.kpiMoney(session.totalDeficitValue()));
        status.setText(" [" + session.status().getDescription() + "] " + (session.warehouseName() == null ? "" : "· " + session.warehouseName() + " "));
        countMode.setText(session.blindCounting() ? "(Cega)" : "(Aberta)");
        countMode.setToolTipText(session.blindCounting() ? "Contagem cega: quantidades esperadas ocultas" : "Contagem aberta");

        boolean isDraft = session.status() == InventoryStatus.DRAFT;
        boolean inProgress = session.status() == InventoryStatus.IN_PROGRESS;
        boolean isClosed = session.status() == InventoryStatus.CLOSED;

        sessionMenu.setActionEnabled(0, isDraft);
        sessionMenu.setActionEnabled(1, inProgress);
        sessionMenu.setActionEnabled(2, !isClosed);
        sessionMenu.setEnabled(!isClosed);
        printPdf.setEnabled(true);
        enableControls(inProgress, barcodeField, manualQty, recordBtn);
    }

    /** Quem conta nunca vê esperado, diferença nem impacto antes do fecho, mesmo que cheguem preenchidos (SPEC-ICF §4.2). */
    static boolean hidesSystemValues(InventorySessionDTO session) {
        return session.blindCounting() && session.status() != InventoryStatus.CLOSED;
    }

    /** Opening, closing, cancelling and printing belong to management; whoever counts only counts (SPEC-ICF §5.4). */
    static void showManagementOnlyTo(boolean manager, JComponent... managementControls) {
        for (JComponent control : managementControls) if (control != null) control.setVisible(manager);
    }

    public static void enableControls(boolean enable, JTextField barcode, JTextField qty, ModernButton recordBtn) {
        if (barcode != null) barcode.setEnabled(enable);
        if (qty != null) qty.setEnabled(enable);
        if (recordBtn != null) recordBtn.setEnabled(enable);
    }
}
