package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * One day's delivery agenda, per truck (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 * {@code vehicleId} is the filter applied (null = all trucks).
 */
public record DeliveryAgendaDTO(
        LocalDate day,
        Long vehicleId,
        List<DeliveryAgendaVehicleDTO> vehicles
) {
}
