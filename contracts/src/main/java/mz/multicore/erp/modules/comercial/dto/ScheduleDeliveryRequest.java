package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDate;

/**
 * Schedule or reschedule the delivery of an approved delivery note: day, period ({@code MORNING} /
 * {@code AFTERNOON}) and fleet vehicle. The rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 */
public record ScheduleDeliveryRequest(
        LocalDate scheduledDate,
        String scheduledPeriod,
        Long vehicleId
) {
}
