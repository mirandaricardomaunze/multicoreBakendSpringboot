package mz.multicore.erp.modules.comercial.dto;

import java.util.List;

/** Entregas de um camião num dia, separadas por período (Manhã / Tarde). */
public record DeliveryAgendaVehicleDTO(
        Long vehicleId,
        String vehicleLabel,
        List<DeliveryAgendaEntryDTO> morning,
        List<DeliveryAgendaEntryDTO> afternoon
) {
}
