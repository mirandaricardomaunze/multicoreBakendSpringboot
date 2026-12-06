package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.gui.components.DateField;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.InlineFeedbackPanel;
import mz.multicore.erp.gui.components.ModernButton;
import mz.multicore.erp.gui.components.ModernPanel;
import mz.multicore.erp.gui.components.Spacing;
import mz.multicore.erp.gui.components.TableCellRenderers;
import mz.multicore.erp.gui.components.TableFilter;
import mz.multicore.erp.gui.components.Typography;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaEntryDTO;
import mz.multicore.erp.modules.comercial.dto.DeliveryAgendaVehicleDTO;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * "Agenda de Entregas" tab (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.5): pick the day (tomorrow by default) and the
 * truck, see the deliveries by truck and period with the delivery status coloured by {@code StatusTone}, and open
 * the guide. The agenda itself (active company, scheduled guides only) is the backend's.
 */
public final class DeliveryAgendaPanel extends JPanel {

    static final int COL_ID = 0, COL_STATUS = 7;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String MORNING = "Manhã", AFTERNOON = "Tarde";

    /** Truck filter option; a null id means every truck. */
    record TruckOption(Long id, String label) {
        @Override public String toString() { return label; }
    }

    private static final TruckOption ALL_TRUCKS = new TruckOption(null, "Todos os camiões");

    private final ComercialApiClient apiClient;
    private final Supplier<List<VehicleDTO>> vehicles;
    private final Consumer<Long> openGuide;
    private final DateField day = new DateField(LocalDate.now().plusDays(1));
    private final JComboBox<TruckOption> truck =
            UIHelper.createComboBox(new TruckOption[]{ALL_TRUCKS}, TruckOption::label);
    private final DefaultTableModel model;
    private final JTable table;
    private final JLabel summary = new JLabel(" ");
    private final InlineFeedbackPanel feedback = new InlineFeedbackPanel();
    private boolean fillingTrucks;

    public DeliveryAgendaPanel(ComercialApiClient apiClient, Supplier<List<VehicleDTO>> vehicles,
                               Consumer<Long> openGuide) {
        this.apiClient = apiClient;
        this.vehicles = vehicles == null ? List::of : vehicles;
        this.openGuide = openGuide;
        setLayout(new BorderLayout(0, 8));
        setBackground(UIHelper.BG_DARK);
        setBorder(new EmptyBorder(Spacing.XS, 0, 0, 0));

        model = new DefaultTableModel(new String[]{"ID", "Período", "Camião", "Nº Guia", "Cliente", "Morada",
                "Contacto", "Estado", "Motivo"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(COL_STATUS).setCellRenderer(TableCellRenderers.status());
        var idColumn = table.getColumnModel().getColumn(COL_ID);
        idColumn.setMinWidth(0); idColumn.setMaxWidth(0); idColumn.setWidth(0);
        table.putClientProperty("customDetailAction", (Runnable) this::openSelected);
        UIHelper.ensureHeadersFit(table);

        truck.addActionListener(e -> { if (!fillingTrucks) loadAgenda(); });
        day.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { dayChanged(); }
            @Override public void removeUpdate(DocumentEvent e) { dayChanged(); }
            @Override public void changedUpdate(DocumentEvent e) { dayChanged(); }
        });
        summary.setFont(Typography.CAPTION);
        summary.setForeground(UIHelper.TEXT_MUTED);

        ModernButton refreshBtn = UIHelper.createRefreshButton(this::refresh);
        ModernButton openBtn = UIHelper.createPrimaryButton("Abrir guia");
        openBtn.setIcon(UIHelper.icon("fas-external-link-alt", 14));
        openBtn.setToolTipText("Mostrar a guia seleccionada na lista das Guias de remessa (ou duplo clique)");
        openBtn.addActionListener(e -> openSelected());
        JPanel filters = TableFilter.bar(TableFilter.label("Dia:"), day, TableFilter.label("Camião:"), truck, summary);
        filters.setBorder(new EmptyBorder(0, 0, Spacing.SM, 0));

        ModernPanel card = new ModernPanel(16);
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD));
        card.add(UIHelper.tableCardTop("Agenda de Entregas", filters, refreshBtn, openBtn), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        card.add(scroll, BorderLayout.CENTER);
        add(feedback, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    /** Reloads the fleet for the truck filter, then the agenda of the chosen day. */
    public void refresh() {
        UIHelper.loadAsync(this, vehicles::get, list -> { setTrucks(list); loadAgenda(); },
                error -> showError("carregar os camiões", error));
    }

    void setTrucks(List<VehicleDTO> fleet) {
        Long chosen = selectedTruckId();
        fillingTrucks = true;
        try {
            truck.removeAllItems();
            truck.addItem(ALL_TRUCKS);
            for (VehicleDTO v : fleet == null ? List.<VehicleDTO>of() : fleet) {
                TruckOption option = new TruckOption(v.id(), v.licensePlate());
                truck.addItem(option);
                if (Objects.equals(v.id(), chosen)) truck.setSelectedItem(option);
            }
        } finally {
            fillingTrucks = false;
        }
    }

    void show(DeliveryAgendaDTO agenda) {
        model.setRowCount(0);
        List<Object[]> rows = rows(agenda);
        rows.forEach(model::addRow);
        long morning = rows.stream().filter(r -> MORNING.equals(r[1])).count();
        String when = agenda == null || agenda.day() == null ? "" : agenda.day().format(DAY);
        summary.setText(rows.isEmpty() ? "Sem entregas agendadas para " + when + "."
                : rows.size() + " entregas · " + MORNING + " " + morning + " · " + AFTERNOON + " " + (rows.size() - morning));
    }

    void openSelected() {
        int row = TableFilter.selectedModelRow(table);
        if (row < 0) {
            feedback.show(FeedbackType.WARNING, "Seleccione uma entrega",
                    "Escolha uma entrega na agenda para abrir a guia.", null, null);
            return;
        }
        openGuide.accept((Long) model.getValueAt(row, COL_ID));
    }

    Long selectedTruckId() {
        return truck.getSelectedItem() instanceof TruckOption option ? option.id() : null;
    }

    DateField dayField() { return day; }
    JComboBox<TruckOption> truckCombo() { return truck; }
    JTable table() { return table; }
    JLabel summary() { return summary; }

    /** One row per delivery: truck by truck, morning before afternoon. */
    static List<Object[]> rows(DeliveryAgendaDTO agenda) {
        List<Object[]> rows = new ArrayList<>();
        if (agenda == null || agenda.vehicles() == null) return rows;
        for (DeliveryAgendaVehicleDTO vehicle : agenda.vehicles()) {
            addRows(rows, MORNING, vehicle.vehicleLabel(), vehicle.morning());
            addRows(rows, AFTERNOON, vehicle.vehicleLabel(), vehicle.afternoon());
        }
        return rows;
    }

    private static void addRows(List<Object[]> rows, String period, String truck, List<DeliveryAgendaEntryDTO> entries) {
        if (entries == null) return;
        for (DeliveryAgendaEntryDTO e : entries) {
            rows.add(new Object[]{e.guideId(), period, blank(truck), e.guideNumber(), blank(e.clientName()),
                    blank(e.address()), blank(e.contact()),
                    e.deliveryStatusLabel() == null ? e.deliveryStatus() : e.deliveryStatusLabel(),
                    blank(e.notDeliveredReason())});
        }
    }

    private void dayChanged() {
        if (day.getDate() != null) loadAgenda();
    }

    private void loadAgenda() {
        LocalDate chosen = day.getDate();
        if (chosen == null) {
            feedback.show(FeedbackType.WARNING, "Dia inválido", "Indique o dia da agenda (aaaa-mm-dd).", null, null);
            return;
        }
        Long truckId = selectedTruckId();
        UIHelper.loadAsync(this, () -> apiClient.deliverySchedule().agenda(chosen, truckId), agenda -> {
            feedback.clear();
            show(agenda);
        }, error -> showError("carregar a agenda", error));
    }

    private void showError(String action, Throwable error) {
        feedback.show(FeedbackType.ERROR, "Não foi possível " + action, error.getMessage(), null, null);
    }

    private static String blank(String value) { return value == null || value.isBlank() ? "—" : value; }
}
