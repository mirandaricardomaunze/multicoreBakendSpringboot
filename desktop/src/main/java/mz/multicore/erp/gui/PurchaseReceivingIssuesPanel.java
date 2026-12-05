package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.PurchaseApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.purchases.dto.GoodsReceiptDiscrepancyDTO;
import mz.multicore.erp.modules.purchases.dto.SupplierReturnDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Compras › Divergências e Devoluções: what arrived damaged or short at a receipt (to claim from the supplier and
 * mark as resolved) and the supplier returns (DF) already issued. See docs/CONFERENCIA_CHEGADA_SPEC.md.
 */
final class PurchaseReceivingIssuesPanel extends JPanel {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String OPEN_ONLY = "Por resolver";
    private static final String LAST_90 = "Últimos 90 dias";

    private final PurchaseApiClient api;
    private final DefaultTableModel discrepancyModel = readOnly("Data", "Encomenda", "Fornecedor", "Artigo", "Tipo",
            "Quantidade", "Valor (MT)", "Notas", "Estado", "Resolução");
    private final DefaultTableModel returnModel = readOnly("Nº DF", "Data", "Compra", "Fornecedor", "Sem IVA (MT)",
            "IVA (MT)", "Total (MT)", "Motivo");
    private final JTable discrepancyTable = new JTable(discrepancyModel);
    private final JComboBox<String> scope = new JComboBox<>(new String[]{OPEN_ONLY, LAST_90});
    private final List<GoodsReceiptDiscrepancyDTO> discrepancies = new ArrayList<>();

    PurchaseReceivingIssuesPanel(PurchaseApiClient api) {
        super(new BorderLayout());
        this.api = api;
        setOpaque(false);
        setBorder(new EmptyBorder(Spacing.XS, 0, 0, 0));
        JTabbedPane tabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Divergências de Recepção", UIHelper.icon("fas-exclamation-triangle", 14, UIHelper.ACCENT_ORANGE),
                discrepancyCard());
        tabs.addTab("Devoluções a Fornecedor (DF)", UIHelper.icon("fas-undo", 14, UIHelper.ACCENT_CYAN), returnCard());
        add(tabs, BorderLayout.CENTER);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) refresh();
        });
    }

    void refresh() {
        boolean openOnly = OPEN_ONLY.equals(scope.getSelectedItem());
        LocalDate today = LocalDate.now();
        UIHelper.loadAsync(this, () -> api.listDiscrepancies(openOnly, today.minusDays(90), today), this::showDiscrepancies,
                error -> UserErrors.toast(this, "carregar as divergências de recepção", error));
        UIHelper.loadAsync(this, () -> api.listSupplierReturns(CurrentUserContext.getCurrentCompanyId()), this::showReturns,
                error -> UserErrors.toast(this, "carregar as devoluções a fornecedor", error));
    }

    private JComponent discrepancyCard() {
        UIHelper.styleTable(discrepancyTable);
        UIHelper.styleComboBox(scope);
        scope.addActionListener(e -> refresh());
        ModernButton resolve = UIHelper.createSuccessButton("Marcar como Resolvida");
        resolve.setIcon(UIHelper.icon("fas-check", 14));
        resolve.addActionListener(e -> resolveSelected());
        ModernButton refresh = UIHelper.createRefreshButton(this::refresh);
        return card("Divergências de Recepção", TableFilter.bar(TableFilter.label("Mostrar:"), scope),
                discrepancyTable, refresh, resolve);
    }

    private JComponent returnCard() {
        JTable table = new JTable(returnModel);
        UIHelper.styleTable(table);
        ModernButton refresh = UIHelper.createRefreshButton(this::refresh);
        return card("Devoluções a Fornecedor (DF)", null, table, refresh);
    }

    private static JComponent card(String title, JComponent filters, JTable table, JComponent... actions) {
        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(new EmptyBorder(Spacing.LG, Spacing.LG, Spacing.LG, Spacing.LG));
        UIHelper.ensureHeadersFit(table);
        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        card.add(UIHelper.tableCardTop(title, filters, actions), BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private void showDiscrepancies(List<GoodsReceiptDiscrepancyDTO> loaded) {
        discrepancies.clear();
        discrepancies.addAll(loaded);
        discrepancyModel.setRowCount(0);
        for (GoodsReceiptDiscrepancyDTO d : loaded) {
            discrepancyModel.addRow(new Object[]{d.occurredOn() == null ? "—" : d.occurredOn().format(DAY),
                    d.orderNumber(), d.supplierName(), d.productName(), d.typeLabel(), DisplayNumbers.qty(d.quantity()),
                    DisplayNumbers.money(d.amount()), d.notes() == null ? "" : d.notes(),
                    d.resolved() ? "Resolvida" : "Por resolver", d.resolutionNotes() == null ? "" : d.resolutionNotes()});
        }
    }

    private void showReturns(List<SupplierReturnDTO> loaded) {
        returnModel.setRowCount(0);
        for (SupplierReturnDTO r : loaded) {
            returnModel.addRow(new Object[]{r.returnNumber(), r.returnDate() == null ? "—" : r.returnDate().format(DAY),
                    r.purchaseNumber(), r.supplierName(), DisplayNumbers.money(r.netAmount()),
                    DisplayNumbers.money(r.taxAmount()), DisplayNumbers.money(r.totalAmount()), r.reason()});
        }
    }

    private void resolveSelected() {
        int view = discrepancyTable.getSelectedRow();
        if (view < 0) {
            ToastManager.show(this, FeedbackType.WARNING, "Seleccione uma divergência na tabela.");
            return;
        }
        GoodsReceiptDiscrepancyDTO selected = discrepancies.get(discrepancyTable.convertRowIndexToModel(view));
        if (selected.resolved()) {
            ToastManager.show(this, FeedbackType.INFO, "Esta divergência já está resolvida.");
            return;
        }
        JTextArea notes = new JTextArea(3, 36);
        notes.setLineWrap(true);
        notes.setWrapStyleWord(true);
        boolean confirmed = new ModernFormDialog(SwingUtilities.getWindowAncestor(this), "Resolver Divergência",
                "fas-check", selected.productName() + " · " + selected.typeLabel() + " · encomenda " + selected.orderNumber(),
                UIHelper.createDialogForm("Como foi resolvida:", new JScrollPane(notes)))
                .setConfirmButton("Marcar como Resolvida", "fas-check").showDialog();
        if (!confirmed) return;
        String text = notes.getText().trim();
        if (text.isEmpty()) {
            ToastManager.show(this, FeedbackType.WARNING, "Indique como a divergência foi resolvida (ex.: nota de crédito do fornecedor).");
            return;
        }
        UIHelper.loadAsync(this, () -> api.resolveDiscrepancy(selected.id(), text), resolved -> {
            ToastManager.success(this, "Divergência marcada como resolvida.");
            refresh();
        }, error -> UserErrors.toast(this, "resolver a divergência", error));
    }

    private static DefaultTableModel readOnly(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }
}
