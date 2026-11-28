package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Agenda de entregas de um dia, por camião (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 * {@code vehicleId} é o filtro aplicado (nulo = todos os camiões).
 */
public record DeliveryAgendaDTO(
        LocalDate day,
        Long vehicleId,
        List<DeliveryAgendaVehicleDTO> vehicles
) {
}
