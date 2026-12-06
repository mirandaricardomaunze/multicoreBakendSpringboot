package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.FleetApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.fleet.dto.RecordMaintenanceRequest;
import mz.multicore.erp.modules.fleet.dto.UpdateServicePlanRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleMaintenanceDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleServiceStatusDTO;
import mz.multicore.erp.modules.fleet.model.MaintenanceType;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Frota › Manutenção (decision 2026-12-04): where each vehicle stands against its service plan (alert at 500 km or
 * 15 days, overdue after), the plan itself, and the maintenance history with its cost (posted as a fleet expense).
 */
final class FleetMaintenanceDialog {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FleetApiClient api;
    private final List<VehicleDTO> vehicles;
    private final JDialog dialog;
    private final JPanel root;
    private final List<VehicleServiceStatusDTO> statuses = new ArrayList<>();
    private final DefaultTableModel statusModel = readOnly("Matrícula", "Viatura", "Plano", "Última revisão", "Km actuais",
            "Próxima (km)", "Faltam (km)", "Próxima (data)", "Faltam (dias)", "Estado");
    private final DefaultTableModel historyModel = readOnly("Data", "Matrícula", "Tipo", "Km", "Oficina", "Descrição",
            "Custo (MT)", "Registado por");
    private final JTable statusTable = new JTable(statusModel);

    private FleetMaintenanceDialog(Window owner, FleetApiClient api, List<VehicleDTO> vehicles) {
        this.api = api;
        this.vehicles = vehicles;
        dialog = new JDialog(owner, "Manutenção da Frota", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(1080, 560);
        dialog.setLocationRelativeTo(owner);
        root = DialogChrome.frame("fas-tools", "Manutenção da Frota",
                "Revisões por quilómetros e por tempo, e o histórico com os custos.", null, null);
        JTabbedPane tabs = new JTabbedPane();
        UIHelper.styleTabbedPaneMulticore(tabs);
        tabs.addTab("Revisões", UIHelper.icon("fas-calendar-check", 14, UIHelper.ACCENT_ORANGE), statusTab());
        tabs.addTab("Histórico", UIHelper.icon("fas-history", 14, UIHelper.ACCENT_CYAN), historyTab());
        root.add(tabs, BorderLayout.CENTER);
        ModernButton record = ButtonStyles.main(UIHelper.createSuccessButton("Registar Manutenção"));
        record.setIcon(UIHelper.icon("fas-plus", 14));
        record.addActionListener(e -> recordMaintenance());
        ModernButton close = ButtonStyles.secondary(UIHelper.createSecondaryButton("Fechar"));
        close.addActionListener(e -> dialog.dispose());
        root.add(DialogChrome.footerWithNote(null, close, record), BorderLayout.SOUTH);
        dialog.setContentPane(root);
    }

    static void show(Window owner, FleetApiClient api, List<VehicleDTO> vehicles) {
        FleetMaintenanceDialog view = new FleetMaintenanceDialog(owner, api, vehicles);
        view.load();
        view.dialog.setVisible(true);
    }

    private JComponent statusTab() {
        UIHelper.styleTable(statusTable);
        ModernButton plan = ButtonStyles.secondary(UIHelper.createSecondaryButton("Plano de Revisão"));
        plan.setIcon(UIHelper.icon("fas-sliders-h", 14));
        plan.addActionListener(e -> editPlan());
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, Spacing.SM, 0));
        bar.setOpaque(false);
        bar.add(plan);
        return withBar(statusTable, bar);
    }

    private JComponent historyTab() {
        JTable table = new JTable(historyModel);
        UIHelper.styleTable(table);
        return withBar(table, null);
    }

    private void load() {
        UIHelper.loadAsync(root, api::serviceStatus, loaded -> {
            statuses.clear();
            statuses.addAll(loaded);
            statusModel.setRowCount(0);
            for (VehicleServiceStatusDTO s : loaded) {
                statusModel.addRow(new Object[]{s.licensePlate(), s.vehicleName(), plan(s.intervalKm(), s.intervalDays()),
                        s.lastServiceDate() == null ? "—" : s.lastServiceDate().format(DAY), km(s.currentOdometerKm()),
                        km(s.nextServiceKm()), km(s.kmRemaining()), s.nextServiceDate() == null ? "—" : s.nextServiceDate().format(DAY),
                        s.daysRemaining() == null ? "—" : s.daysRemaining(), s.statusLabel()});
            }
        }, error -> UserErrors.toast(root, "carregar as revisões da frota", error));
        UIHelper.loadAsync(root, api::listMaintenance, loaded -> {
            historyModel.setRowCount(0);
            for (VehicleMaintenanceDTO m : loaded) {
                historyModel.addRow(new Object[]{m.serviceDate().format(DAY), m.licensePlate(), m.typeLabel(), km(m.odometerKm()),
                        m.workshop() == null ? "—" : m.workshop(), m.description(), DisplayNumbers.money(m.cost()),
                        m.createdBy() == null ? "—" : m.createdBy()});
            }
        }, error -> UserErrors.toast(root, "carregar o histórico de manutenção", error));
    }

    private void recordMaintenance() {
        if (vehicles.isEmpty()) {
            ToastManager.show(root, FeedbackType.WARNING, "Registe primeiro uma viatura.");
            return;
        }
        JComboBox<VehicleDTO> vehicle = new JComboBox<>(vehicles.toArray(new VehicleDTO[0]));
        vehicle.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                VehicleDTO v = (VehicleDTO) value;
                String text = v == null ? "" : v.licensePlate() + " — " + v.make() + " " + v.model();
                return super.getListCellRendererComponent(list, text, index, selected, focus);
            }
        });
        UIHelper.styleComboBox(vehicle);
        JComboBox<MaintenanceType> type = new JComboBox<>(MaintenanceType.values());
        type.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list, value == null ? "" : ((MaintenanceType) value).label(),
                        index, selected, focus);
            }
        });
        UIHelper.styleComboBox(type);
        DateField date = new DateField(LocalDate.now());
        JTextField odometer = new JTextField();
        UIHelper.styleTextField(odometer);
        vehicle.addActionListener(e -> fillOdometer(vehicle, odometer));
        fillOdometer(vehicle, odometer);
        JTextField workshop = new JTextField();
        UIHelper.styleTextField(workshop);
        JTextField description = new JTextField();
        UIHelper.styleTextField(description);
        MoneyField cost = new MoneyField();
        JPanel form = UIHelper.createDialogForm("Viatura:", vehicle, "Tipo:", type, "Data (yyyy-MM-dd):", date,
                "Quilómetros:", odometer, "Oficina:", workshop, "Trabalho feito:", description, "Custo (MT):", cost);
        ModernFormDialog formDialog = new ModernFormDialog(dialog, "Registar Manutenção", "fas-tools",
                "O custo é lançado na contabilidade como gasto da frota, pago pela Caixa. Uma revisão reinicia a contagem.", form)
                .setConfirmButton("Registar", "fas-check");
        formDialog.setOnSaveAsync(() -> {
            RecordMaintenanceRequest request = new RecordMaintenanceRequest(((VehicleDTO) vehicle.getSelectedItem()).id(),
                    (MaintenanceType) type.getSelectedItem(), date.value(), decimal(odometer.getText(), "os quilómetros"),
                    workshop.getText(), description.getText(), cost.value());
            return () -> api.recordMaintenance(request);
        });
        if (formDialog.showDialog()) {
            ToastManager.success(root, "Manutenção registada.");
            load();
        }
    }

    private void editPlan() {
        int view = statusTable.getSelectedRow();
        if (view < 0) {
            ToastManager.show(root, FeedbackType.WARNING, "Seleccione uma viatura na tabela.");
            return;
        }
        VehicleServiceStatusDTO selected = statuses.get(statusTable.convertRowIndexToModel(view));
        JTextField km = new JTextField(selected.intervalKm() == null ? "" : String.valueOf(selected.intervalKm()));
        JTextField days = new JTextField(selected.intervalDays() == null ? "" : String.valueOf(selected.intervalDays()));
        UIHelper.styleTextField(km);
        UIHelper.styleTextField(days);
        ModernFormDialog formDialog = new ModernFormDialog(dialog, "Plano de Revisão — " + selected.licensePlate(),
                "fas-sliders-h", "Revisão a cada X km e/ou a cada Y dias. Deixe os dois vazios para tirar o plano.",
                UIHelper.createDialogForm("A cada (km):", km, "A cada (dias):", days))
                .setConfirmButton("Guardar Plano", "fas-check");
        formDialog.setOnSaveAsync(() -> {
            UpdateServicePlanRequest request = new UpdateServicePlanRequest(integer(km.getText(), "o intervalo em km"),
                    integer(days.getText(), "o intervalo em dias"));
            return () -> api.setServicePlan(selected.vehicleId(), request);
        });
        if (formDialog.showDialog()) {
            ToastManager.success(root, "Plano de revisão guardado.");
            load();
        }
    }

    private static void fillOdometer(JComboBox<VehicleDTO> vehicle, JTextField odometer) {
        VehicleDTO v = (VehicleDTO) vehicle.getSelectedItem();
        odometer.setText(v == null || v.currentOdometerKm() == null ? "" : v.currentOdometerKm().stripTrailingZeros().toPlainString());
    }

    private static BigDecimal decimal(String text, String what) {
        try {
            return new BigDecimal(MoneyField.normalize(text.trim()));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Indique " + what + " em número.");
        }
    }

    private static Integer integer(String text, String what) {
        if (text == null || text.isBlank()) return null;
        try {
            return Integer.parseInt(text.trim().replace(".", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Indique " + what + " em número inteiro.");
        }
    }

    private static String plan(Integer km, Integer days) {
        if (km == null && days == null) return "Sem plano";
        return (km == null ? "" : DisplayNumbers.qty(BigDecimal.valueOf(km)) + " km") + (km != null && days != null ? " / " : "")
                + (days == null ? "" : days + " dias");
    }

    private static String km(BigDecimal value) {
        return value == null ? "—" : DisplayNumbers.qty(value);
    }

    private static JComponent withBar(JTable table, JComponent bar) {
        JPanel panel = new JPanel(new BorderLayout(0, Spacing.SM));
        panel.setOpaque(false);
        if (bar != null) panel.add(bar, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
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
