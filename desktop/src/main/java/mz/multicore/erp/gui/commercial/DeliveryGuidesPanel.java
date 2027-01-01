package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.desktop.client.PrintApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.DeliveryGuideDTO;
import mz.multicore.erp.modules.comercial.dto.ClientDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

/** List and approval flow of delivery guides; a seller issues, invoices and prints them, managers decide (2026-12-31). */
public final class DeliveryGuidesPanel extends JPanel {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final ComercialApiClient apiClient;
    private final Runnable ordersRefresh;
    private final Supplier<List<ClientDTO>> clients;
    private final Supplier<List<WarehouseDTO>> warehouses;
    private final PrintApiClient printApiClient;
    private final DefaultTableModel model;
    private JComboBox<String> guideBusinessUnitCombo;
    private final JTable table;
    private final InlineFeedbackPanel feedback = new InlineFeedbackPanel();
    private final DeliveryScheduleActions deliveryActions;
    private List<DeliveryGuideDTO> guides = List.of();

    public DeliveryGuidesPanel(ComercialApiClient apiClient, Runnable ordersRefresh) {
        this(apiClient, ordersRefresh, null, List::of, List::of, null);
    }

    public DeliveryGuidesPanel(ComercialApiClient apiClient, Runnable ordersRefresh,
                               Runnable openWarehouseTransfers) {
        this(apiClient, ordersRefresh, openWarehouseTransfers, List::of, List::of, null);
    }

    public DeliveryGuidesPanel(ComercialApiClient apiClient, Runnable ordersRefresh,
                               Runnable openWarehouseTransfers,
                               Supplier<List<ClientDTO>> clients,
                               Supplier<List<WarehouseDTO>> warehouses) {
        this(apiClient, ordersRefresh, openWarehouseTransfers, clients, warehouses, null);
    }

    public DeliveryGuidesPanel(ComercialApiClient apiClient, Runnable ordersRefresh,
                               Runnable openWarehouseTransfers,
                               Supplier<List<ClientDTO>> clients,
                               Supplier<List<WarehouseDTO>> warehouses,
                               PrintApiClient printApiClient) {
        this.apiClient = apiClient;
        this.ordersRefresh = ordersRefresh;
        this.clients = clients;
        this.warehouses = warehouses;
        this.printApiClient = printApiClient;
        setLayout(new BorderLayout(0, 8));
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.XS, 0, 0, 0));
        ModernButton transfersBtn = null;
        if (openWarehouseTransfers != null) {
            transfersBtn = UIHelper.createSecondaryButton("Transferências entre Armazéns");
            transfersBtn.setIcon(UIHelper.icon("fas-truck", 14));
            transfersBtn.setToolTipText("Estas guias vão para o cliente. Para mover mercadoria entre "
                    + "armazéns da empresa, use a Guia de Transferência (em Stock).");
            transfersBtn.addActionListener(e -> openWarehouseTransfers.run());
        }
        add(feedback, BorderLayout.NORTH);
        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));
        model = new DefaultTableModel(new String[]{"ID", "Nº Guia", "Data", "Encomenda", "Cliente", "Armazém",
                "Responsável", "Viatura", "Total", "Estado", "Negócio", "Fatura"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(8).setCellRenderer(TableCellRenderers.money());
        table.getColumnModel().getColumn(9).setCellRenderer(TableCellRenderers.status());
        hideColumn(0);
        table.putClientProperty("customDetailAction", (Runnable) this::showPackages);
        JTextField search = TableFilter.searchField("Nº guia, encomenda, cliente ou viatura…");
        guideBusinessUnitCombo = TableFilter.combo("Todos os negócios");
        JComboBox<String> status = TableFilter.combo("Todos os estados",
                "Pendente de aprovação", "Aprovado", "Rejeitado", "Cancelado");
        JComboBox<String> periodo = TableFilter.periodCombo();
        TableFilter.install(table, search,
                List.of(
                        new TableFilter.ColumnFilter(status, 9),
                        new TableFilter.ColumnFilter(guideBusinessUnitCombo, 10)),
                List.of(new TableFilter.PeriodFilter(periodo, 2)));
        ModernButton refreshBtn = UIHelper.createRefreshButton(this::refresh);
        ActionMenuButton more = SellerActions.keep(UIHelper.createActionMenuButton("Mais acções")
                .addAction("Nova guia avulsa", UIHelper.icon("fas-plus", 14, UIHelper.APPROVED_GREEN), this::createStandalone)
                .addAction("Ver caixas e unidades", UIHelper.icon("fas-boxes", 14), this::showPackages)
                .addAction("Imprimir", UIHelper.icon("fas-print", 14), this::print)
                .addAction("Cancelar", UIHelper.icon("fas-ban", 14), this::cancel)
                .addAction("Rejeitar", UIHelper.icon("fas-times", 14), this::reject), "Nova guia avulsa", "Ver caixas e unidades", "Imprimir");
        deliveryActions = new DeliveryScheduleActions(this, apiClient, this::selectedGuide, feedback, this::refresh);
        ActionMenuButton delivery = SellerActions.hidden(deliveryActions.menu());
        ModernButton approve = SellerActions.hidden(TableEmptyState.notANextStep(button("Aprovar", "fas-check", UIHelper.createSecondaryButton("Aprovar"), this::approve)));
        ModernButton bill = button("Faturar", "fas-file-invoice-dollar", UIHelper.createPrimaryButton("Faturar"), this::bill);
        ModernButton peekToggleBtn = UIHelper.createSecondaryButton("");
        peekToggleBtn.setIcon(UIHelper.icon("fas-columns", 12));
        peekToggleBtn.setToolTipText("Espreitar detalhes da guia (Espaço)");
        peekToggleBtn.getAccessibleContext().setAccessibleName("Espreitar guia");
        peekToggleBtn.setPreferredSize(new Dimension(30, UIHelper.FORM_CONTROL_HEIGHT));

        JPanel filters = TableFilter.bar(search, TableFilter.label("Negócio:"), guideBusinessUnitCombo,
                TableFilter.label("Estado:"), status, TableFilter.label("Data:"), periodo, peekToggleBtn);
        filters.setBorder(new EmptyBorder(0, 0, Spacing.SM, 0));
        card.add(transfersBtn == null
                ? UIHelper.tableCardTop("Guias de Remessa", filters, refreshBtn, more, delivery, bill, approve)
                : UIHelper.tableCardTop("Guias de Remessa", filters, refreshBtn, transfersBtn, more, delivery, bill, approve),
                BorderLayout.NORTH);

        UIHelper.ensureHeadersFit(table);
        SelfApprovalGuard.bind(table, this::creatorIfPending, approve, more.actionsNamed("Rejeitar")[0]);
        TableQuickPeekController peekController = TableQuickPeekController.install(table, card, (peek, mr) ->
                DeliveryGuidesOperationsCoordinator.populatePeek(peek, model, mr, this::showPackages));
        peekToggleBtn.addActionListener(e -> peekController.toggle());

        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        card.add(scroll, BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    /** Selects the guide in the list (opened from the Agenda de Entregas); false when it is not listed. */
    public boolean showGuide(Long id) { return TableRowLocator.select(table, row -> guideId(row).equals(id)); }

    private void createStandalone() {
        try {
            DeliveryGuideDTO created = StandaloneDeliveryGuideDialog.show(this, apiClient, clients.get(), warehouses.get());
            if (created != null) {
                ToastManager.success(this, "Guia " + created.guideNumber() + " criada e submetida para aprovação.");
                refresh();
            }
        } catch (IllegalArgumentException missingData) {
            showError("criar guia", missingData);
        }
    }

    private ModernButton button(String text, String icon, ModernButton button, Runnable action) {
        button.setText(text);
        button.setIcon(UIHelper.icon(icon, 14));
        button.addActionListener(e -> action.run());
        return button;
    }

    public void refresh() {
        Long companyId = CurrentUserContext.getCurrentCompanyId();
        UIHelper.loadAsync(this, () -> apiClient.getDeliveryGuidesByCompany(companyId), loaded -> {
            model.setRowCount(0);
            guides = loaded;
            Set<String> bus = new TreeSet<>();
            for (DeliveryGuideDTO guide : guides) {
                String buName = guide.businessUnitName() != null && !guide.businessUnitName().isBlank() ? guide.businessUnitName() : "—";
                if (!"—".equals(buName)) bus.add(buName);
                model.addRow(new Object[]{guide.id(), guide.guideNumber(),
                    guide.guideDate() == null ? "—" : guide.guideDate().format(DATE_TIME),
                    guide.orderNumber() == null ? "Guia avulsa" : guide.orderNumber(),
                    guide.clientName(), guide.warehouseName(), blank(guide.responsible()), blank(guide.vehicle()),
                    guide.totalAmount(), guide.status(), buName, blank(guide.invoiceNumber())});
            }
            if (guideBusinessUnitCombo != null) {
                Object prev = guideBusinessUnitCombo.getSelectedItem();
                guideBusinessUnitCombo.removeAllItems();
                guideBusinessUnitCombo.addItem("Todos os negócios");
                for (String b : bus) guideBusinessUnitCombo.addItem(b);
                if (prev != null) guideBusinessUnitCombo.setSelectedItem(prev);
            }
        }, error -> showError("carregar guias", error));
    }

    private Long guideId(int row) { return (Long) model.getValueAt(row, 0); }
    private String guideNumber(int row) { return String.valueOf(model.getValueAt(row, 1)); }
    public void setVehicles(Supplier<List<VehicleDTO>> vehicles) { deliveryActions.setVehicles(vehicles); }
    private DeliveryScheduleActions.Guide selectedGuide() {
        int row = selected("tratar a entrega");
        return row < 0 ? null : new DeliveryScheduleActions.Guide(guideId(row), guideNumber(row));
    }

    private void approve() {
        int row = selected("aprovar");
        if (row < 0 || !pending(row)) return;
        DeliveryGuidesOperationsCoordinator.approve(this, guideId(row), guideNumber(row), apiClient, feedback, this::refreshBoth);
    }

    private void bill() {
        int row = selected("faturar");
        if (row < 0) return;
        DeliveryGuideBillingAction.bill(this, guideId(row), guideNumber(row), apiClient, feedback, this::refreshBoth);
    }

    private void reject() {
        int row = selected("rejeitar");
        if (row < 0 || !pending(row)) return;
        DeliveryGuidesOperationsCoordinator.reject(this, guideId(row), guideNumber(row), apiClient, feedback, this::refreshBoth);
    }

    private void cancel() {
        int row = selected("cancelar");
        if (row < 0 || !pending(row)) return;
        DeliveryGuidesOperationsCoordinator.cancel(this, guideId(row), guideNumber(row), apiClient, feedback, this::refreshBoth);
    }

    private void print() {
        int row = selected("imprimir");
        if (row < 0) return;
        DeliveryGuidesOperationsCoordinator.print(this, guideId(row), guideNumber(row), apiClient, printApiClient, this::refresh, feedback);
    }

    private void showPackages() {
        int row = selected("consultar");
        if (row < 0) return;
        DeliveryGuidesOperationsCoordinator.showPackagesModal(this, guideId(row), apiClient, feedback);
    }

    private int selected(String action) {
        int row = TableFilter.selectedModelRow(table);
        if (row < 0) feedback.show(FeedbackType.WARNING, "Seleccione uma guia",
                "Escolha uma guia na tabela para " + action + ".", null, null);
        return row;
    }

    private boolean pending(int row) {
        if ("PENDING_APPROVAL".equals(String.valueOf(model.getValueAt(row, 9)))) return true;
        feedback.show(FeedbackType.WARNING, "Acção indisponível",
                "Esta acção só é permitida para guias pendentes de aprovação.", null, null);
        return false;
    }

    private String creatorIfPending(int row) { return "PENDING_APPROVAL".equals(guides.get(row).status()) ? guides.get(row).createdBy() : null; }
    private void refreshBoth() { refresh(); if (ordersRefresh != null) ordersRefresh.run(); }
    private void hideColumn(int index) {
        var column = table.getColumnModel().getColumn(index);
        column.setMinWidth(0); column.setMaxWidth(0); column.setWidth(0);
    }
    private static String blank(String value) { return value == null || value.isBlank() ? "—" : value; }
    private void showError(String action, Throwable error) {
        feedback.show(FeedbackType.ERROR, "Não foi possível " + action, error.getMessage(), null, null);
    }
}
