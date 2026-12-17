package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryApiClient;
import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.inventory.dto.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.List;

/** Panel for Physical Count, Reconciliation and Automatic Inventory Adjustment. */
public class PhysicalInventoryPanel extends JPanel {

    private final InventoryPhysicalCountingApiClient apiClient;
    private final PhysicalInventoryOperationsCoordinator coordinator;
    private final PhysicalInventorySaveFeedback saveFeedback = new PhysicalInventorySaveFeedback();
    private final PhysicalInventoryCountSheetAction countSheetAction;

    private JComboBox<String> sessionCombo;
    private JLabel statusLabel, countModeLabel;
    private JTextField barcodeScanField, manualQtyField, searchField;
    private ModernButton recordCountBtn, newSessionBtn, refreshBtn, peekToggleBtn;
    private ActionMenuButton sessionActionsMenu, printPdfBtn;
    private JLabel kpiTotalItems, kpiCountedItems, kpiSurplusVal, kpiDeficitVal;
    private JTable itemsTable;
    private DefaultTableModel tableModel;
    private List<InventorySessionDTO> activeSessions = List.of();
    private InventorySessionDTO currentSession;

    public PhysicalInventoryPanel(InventoryPhysicalCountingApiClient apiClient) { this(apiClient, null); }

    public PhysicalInventoryPanel(InventoryPhysicalCountingApiClient apiClient, InventoryApiClient inventoryApiClient) {
        this.apiClient = apiClient;
        this.coordinator = new PhysicalInventoryOperationsCoordinator(apiClient, inventoryApiClient);
        this.countSheetAction = new PhysicalInventoryCountSheetAction(inventoryApiClient);
        setLayout(new BorderLayout(0, 6)); setOpaque(false);
        setBorder(new EmptyBorder(Spacing.XS, Spacing.XS, Spacing.XS, Spacing.XS));

        initTable();
        initActions();
        add(buildCenterPanel(), BorderLayout.CENTER);
        // After the bar: the table needs the scan field and the Registar button already created.
        PhysicalInventoryTableHelper.configureTableInteractions(this, itemsTable, tableModel, barcodeScanField,
                recordCountBtn, () -> currentSession, apiClient, this::applySessionUpdated, saveFeedback);
        refreshSessions();
    }

    private void initActions() {
        newSessionBtn = UIHelper.createSuccessButton("Nova Sessão");
        newSessionBtn.setIcon(UIHelper.icon("fas-plus", 13, Color.WHITE));
        newSessionBtn.addActionListener(e -> coordinator.openNewSessionDialog(this, newSessionBtn, this::refreshSessions));
        sessionActionsMenu = UIHelper.createActionMenuButton("Ciclo da Sessão")
                .addAction("Iniciar Contagem", UIHelper.icon("fas-play", 13, UIHelper.APPROVED_GREEN),
                        () -> coordinator.handleStartCounting(this, currentSession, sessionActionsMenu, this::applySessionUpdated))
                .addAction("Fecho & Acerto", UIHelper.icon("fas-check-double", 13, UIHelper.PENDING_YELLOW),
                        () -> coordinator.handleCloseSession(this, currentSession, sessionActionsMenu, this::applySessionUpdated))
                .addAction("Cancelar Sessão", UIHelper.icon("fas-times", 13, UIHelper.REJECTED_RED),
                        () -> coordinator.handleCancelSession(this, currentSession, sessionActionsMenu, this::applySessionUpdated));
        refreshBtn = UIHelper.createRefreshButton(this::refreshSessions);
        printPdfBtn = UIHelper.createActionMenuButton("Imprimir")
                .addAction("Dossiê PDF", UIHelper.icon("fas-file-pdf", 13, UIHelper.ACCENT_BLUE), () -> coordinator.handlePrintPdf(this, currentSession, printPdfBtn))
                .addAction("Folha de Contagem", UIHelper.icon("fas-clipboard-list", 13, UIHelper.APPROVED_GREEN), () -> countSheetAction.open(this, printPdfBtn));
        PhysicalInventoryViewCoordinator.showManagementOnlyTo(SignedInUser.isManagerOrAdmin(), newSessionBtn, sessionActionsMenu, printPdfBtn);
    }

    private JPanel buildCenterPanel() {
        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        JPanel kpiGrid = KpiCard.createGrid(4);
        kpiTotalItems = new JLabel("0"); kpiCountedItems = new JLabel("0");
        kpiSurplusVal = new JLabel("0,00 MT"); kpiDeficitVal = new JLabel("0,00 MT");

        kpiGrid.add(KpiCard.createInteractiveMetricCard("Total de Produtos", kpiTotalItems, "Itens no inventário", "fas-boxes", UIHelper.ACCENT_BLUE,
                "Clique para limpar filtros e ver todos os itens", () -> { if (searchField != null) searchField.setText(""); }));
        kpiGrid.add(KpiCard.createInteractiveMetricCard("Produtos Contados", kpiCountedItems, "Itens bipados/registados", "fas-tasks", UIHelper.APPROVED_GREEN,
                "Clique para focar a pesquisa", () -> { if (searchField != null) searchField.requestFocusInWindow(); }));
        kpiGrid.add(KpiCard.createInteractiveMetricCard("Sobras (MT)", kpiSurplusVal, "Impacto positivo de stock", "fas-arrow-up", UIHelper.ACCENT_CYAN,
                "Clique para filtrar produtos com sobra", () -> { if (searchField != null) searchField.setText("+"); }));
        kpiGrid.add(KpiCard.createInteractiveMetricCard("Faltas (MT)", kpiDeficitVal, "Impacto negativo de stock", "fas-arrow-down", UIHelper.REJECTED_RED,
                "Clique para filtrar produtos com falta", () -> { if (searchField != null) searchField.setText("-"); }));

        center.add(saveFeedback.withHelpBelow(kpiGrid), BorderLayout.NORTH);
        center.add(buildTableCard(), BorderLayout.CENTER);
        return center;
    }

    private ModernPanel buildTableCard() {
        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));
        card.add(UIHelper.tableCardTop("Inventário Físico & Reconciliação", buildCardToolbar(),
                refreshBtn, printPdfBtn, sessionActionsMenu, newSessionBtn), BorderLayout.NORTH);

        UIHelper.ensureHeadersFit(itemsTable);
        TableQuickPeekController peekController = TableQuickPeekController.install(itemsTable, card,
                (peek, mr) -> PhysicalInventoryViewCoordinator.populatePeek(peek, tableModel, mr));
        if (peekToggleBtn != null) peekToggleBtn.addActionListener(e -> peekController.toggle());

        JScrollPane scroll = new JScrollPane(itemsTable);
        UIHelper.styleScrollPane(scroll);
        card.add(scroll, BorderLayout.CENTER);
        card.add(saveFeedback.withStatusAbove(ClientTablePagination.install(itemsTable)), BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildCardToolbar() {
        sessionCombo = new JComboBox<>();
        UIHelper.styleComboBox(sessionCombo);
        sessionCombo.setPreferredSize(new Dimension(190, UIHelper.FORM_CONTROL_HEIGHT));
        sessionCombo.addActionListener(e -> onSessionSelected());

        statusLabel = new JLabel("—");
        statusLabel.setFont(Typography.BODY_BOLD); statusLabel.setForeground(UIHelper.TEXT_LIGHT);

        countModeLabel = new JLabel("");
        countModeLabel.setFont(Typography.CAPTION.deriveFont(Font.ITALIC)); countModeLabel.setForeground(UIHelper.ACCENT_BLUE);

        searchField = TableFilter.searchField("Pesquisar na contagem…");
        searchField.setPreferredSize(new Dimension(200, UIHelper.FORM_CONTROL_HEIGHT));
        TableFilter.install(itemsTable, searchField);

        barcodeScanField = new JTextField(10);
        UIHelper.styleTextField(barcodeScanField);
        barcodeScanField.setPreferredSize(new Dimension(130, UIHelper.FORM_CONTROL_HEIGHT));
        barcodeScanField.setToolTipText("Bipar ou introduzir Código de Barras / SKU (Enter para adicionar)");
        barcodeScanField.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) { if (e.getKeyCode() == KeyEvent.VK_ENTER) handleBarcodeScan(); }
        });

        manualQtyField = new JTextField("1", 3);
        UIHelper.styleTextField(manualQtyField);
        manualQtyField.setPreferredSize(new Dimension(45, UIHelper.FORM_CONTROL_HEIGHT));
        manualQtyField.setHorizontalAlignment(JTextField.RIGHT);

        recordCountBtn = UIHelper.createSuccessButton("Registar"); recordCountBtn.setEnabled(false); // only with a session being counted
        recordCountBtn.setIcon(UIHelper.icon("fas-barcode", 13, Color.WHITE));
        recordCountBtn.addActionListener(e -> handleBarcodeScan());

        peekToggleBtn = UIHelper.createSecondaryButton("");
        peekToggleBtn.setIcon(UIHelper.icon("fas-columns", 12));
        peekToggleBtn.setToolTipText("Espreitar item seleccionado (Espaço)");
        peekToggleBtn.getAccessibleContext().setAccessibleName("Espreitar item");
        peekToggleBtn.setPreferredSize(new Dimension(30, UIHelper.FORM_CONTROL_HEIGHT));

        return PhysicalInventoryViewCoordinator.buildToolbar(
                sessionCombo, statusLabel, countModeLabel, searchField,
                barcodeScanField, manualQtyField, recordCountBtn, peekToggleBtn
        );
    }

    private void initTable() {
        String[] cols = {"Código", "Produto", "Esperado", "Contado", "Diferença", "Custo Unit. (MT)", "Impacto (MT)", "Notas"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int column) { return column == 3 || column == 7; }
        };
        itemsTable = new JTable(tableModel);
        UIHelper.styleTable(itemsTable);
    }

    private void refreshSessions() {
        if (apiClient == null) return;
        UIHelper.loadAsync(this, apiClient::listSessions, sessions -> {
            this.activeSessions = sessions == null ? List.of() : sessions;
            sessionCombo.removeAllItems();
            for (InventorySessionDTO s : activeSessions) sessionCombo.addItem(s.inventoryNumber() + " - " + s.description());
            if (!activeSessions.isEmpty()) {
                sessionCombo.setSelectedIndex(0);
                onSessionSelected();
            } else {
                currentSession = null; PhysicalInventoryViewCoordinator.showNoSession(itemsTable, tableModel, SignedInUser.isManagerOrAdmin());
                updateKpiAndButtons();
            }
        }, null);
    }

    private void onSessionSelected() {
        int idx = sessionCombo.getSelectedIndex();
        if (idx >= 0 && idx < activeSessions.size() && apiClient != null) {
            Long id = activeSessions.get(idx).id();
            UIHelper.loadAsync(this, () -> apiClient.getSessionById(id), this::applySessionUpdated, null);
        }
    }

    private void applySessionUpdated(InventorySessionDTO updated) {
        this.currentSession = updated;
        PhysicalInventoryViewCoordinator.populateTable(tableModel, updated);
        updateKpiAndButtons();
    }

    private void updateKpiAndButtons() {
        PhysicalInventoryViewCoordinator.updateKpiAndButtons(
                currentSession, kpiTotalItems, kpiCountedItems, kpiSurplusVal, kpiDeficitVal,
                statusLabel, countModeLabel, sessionActionsMenu, printPdfBtn,
                barcodeScanField, manualQtyField, recordCountBtn
        );
    }

    public void handleBarcodeScan() {
        if (currentSession == null) {
            ToastManager.show(this, FeedbackType.WARNING, "Abra ou seleccione uma sessão de inventário antes de registar contagens.");
            return;
        }
        String code = barcodeScanField.getText() != null ? barcodeScanField.getText().trim() : "";
        if (code.isEmpty()) {
            ToastManager.show(this, FeedbackType.WARNING, "Indique ou bipe o código do produto antes de registar a contagem.");
            barcodeScanField.requestFocusInWindow();
            return;
        }
        BigDecimal qty;
        try {
            qty = PhysicalInventoryCountParser.parse(manualQtyField.getText());
            UIHelper.clearFieldInvalid(manualQtyField);
        } catch (IllegalArgumentException ex) {
            UIHelper.markFieldInvalid(manualQtyField, ex.getMessage());
            ToastManager.show(this, FeedbackType.WARNING, ex.getMessage());
            manualQtyField.requestFocusInWindow();
            return;
        }
        UpdateInventoryItemCountRequest req = new UpdateInventoryItemCountRequest(null, qty, code, true, null);
        UIHelper.submitAsync(recordCountBtn, () -> apiClient.recordCount(currentSession.id(), req), updated -> {
            applySessionUpdated(updated);
            saveFeedback.saved(code + " · +" + PhysicalInventoryFormat.quantity(qty));
            barcodeScanField.setText("");
            barcodeScanField.requestFocusInWindow();
        }, ex -> { saveFeedback.failed(ex.getMessage()); ToastManager.show(this, FeedbackType.ERROR, "Erro no bipamento: " + ex.getMessage()); });
    }

    JTable getItemsTable() { return itemsTable; }
    JTextField getBarcodeScanField() { return barcodeScanField; }
    JTextField getManualQtyField() { return manualQtyField; }
    ActionMenuButton getPrintMenu() { return printPdfBtn; }
    JLabel[] getKpiLabels() { return new JLabel[]{kpiTotalItems, kpiCountedItems, kpiSurplusVal, kpiDeficitVal}; }
}
