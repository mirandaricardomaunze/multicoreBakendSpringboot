package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.gui.components.DateField;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.FormField;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ScheduleDeliveryRequest;
import mz.multicore.erp.modules.fleet.dto.VehicleDTO;
import mz.multicore.erp.modules.fleet.model.VehicleStatus;

import javax.swing.*;
import java.time.LocalDate;
import java.util.List;

/**
 * Fields of "Agendar entrega" (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1): day (tomorrow by default),
 * morning/afternoon and an operational truck of the fleet. Only presence is checked here; the backend owns
 * the rules (approved guide, day not in the past, truck of the active company).
 */
final class ScheduleDeliveryForm {

    enum Period {
        MORNING("Manhã"), AFTERNOON("Tarde");

        private final String label;

        Period(String label) { this.label = label; }

        String label() { return label; }
    }

    private final DateField date = new DateField(LocalDate.now().plusDays(1));
    private final JComboBox<Period> period = UIHelper.createComboBox(Period.values(), Period::label);
    private final JComboBox<VehicleDTO> vehicle;

    ScheduleDeliveryForm(List<VehicleDTO> vehicles) {
        VehicleDTO[] operational = vehicles.stream()
                .filter(v -> v.status() == VehicleStatus.OPERATIONAL)
                .toArray(VehicleDTO[]::new);
        vehicle = UIHelper.createComboBox(operational, ScheduleDeliveryForm::vehicleLabel);
    }

    JComponent build() {
        return UIHelper.createDialogForm(
                "", new FormField("Dia da entrega", date, true, "Não pode ser anterior a hoje."),
                "Período:", period,
                "", new FormField("Camião", vehicle, true, "Só viaturas operacionais da frota."));
    }

    ScheduleDeliveryRequest toRequest() {
        LocalDate day = date.getDate();
        if (day == null) throw FieldValidationException.of(date, "Indique o dia da entrega (aaaa-mm-dd).");
        if (!(vehicle.getSelectedItem() instanceof VehicleDTO truck)) {
            throw FieldValidationException.of(vehicle,
                    "Escolha o camião. Se a lista está vazia, registe ou ponha operacional uma viatura na Frota.");
        }
        Period chosen = (Period) period.getSelectedItem();
        return new ScheduleDeliveryRequest(day, (chosen == null ? Period.MORNING : chosen).name(), truck.id());
    }

    DateField dateField() { return date; }
    JComboBox<Period> periodCombo() { return period; }
    JComboBox<VehicleDTO> vehicleCombo() { return vehicle; }

    private static String vehicleLabel(VehicleDTO v) {
        String model = ((v.make() == null ? "" : v.make()) + " " + (v.model() == null ? "" : v.model())).trim();
        return model.isEmpty() ? v.licensePlate() : v.licensePlate() + " — " + model;
    }
}
