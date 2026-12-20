package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.inventory.dto.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Coordinator for presentation, table rendering, toolbar and KPIs of the physical inventory. */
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
                    // Not counted yet: blank, never "0,00" with a false shortage (SPEC-ICF §5.1).
                    item.counted() ? PhysicalInventoryFormat.quantity(item.countedQuantity()) : "",
                    blind ? PhysicalInventoryFormat.HIDDEN : !item.counted() ? "" : PhysicalInventoryFormat.signedQuantity(item.difference()),
                    PhysicalInventoryFormat.money(item.unitCost()),
                    blind ? PhysicalInventoryFormat.HIDDEN : !item.counted() ? "" : PhysicalInventoryFormat.signedMoney(item.financialImpact()),
                    item.notes() != null ? item.notes() : ""
            });
        }
    }

    /** No session at all: an empty table that says what to do next, for the manager or for whoever counts. */
    static void showNoSession(JTable table, DefaultTableModel model, boolean manager) {
        if (model != null) model.setRowCount(0);
        if (table != null) table.putClientProperty("emptyText", manager
                ? "Sem inventário aberto. Use Nova Sessão para começar." : "Sem contagem em curso. Peça ao gestor que inicie uma.");
    }

    public static void populatePeek(QuickPeekPanel peek, DefaultTableModel tableModel, int row) {
        PhysicalInventoryPeek.populate(peek, tableModel, row);
    }

    public static JPanel buildToolbar(
            JComboBox<String> sessionCombo, JLabel statusLabel, JLabel countModeLabel,
            JTextField searchField, JTextField barcodeField,
            JTextField manualQty, ModernButton recordBtn, ModernButton peekBtn
    ) {
        // A single row, as on the other screens: without room, the search and the selector shrink instead of leaving the window.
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
            status.setText(" "); countMode.setText("");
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

    /** The counter never sees expected, difference or impact before closing, even if they arrive filled in (SPEC-ICF §4.2). */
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
