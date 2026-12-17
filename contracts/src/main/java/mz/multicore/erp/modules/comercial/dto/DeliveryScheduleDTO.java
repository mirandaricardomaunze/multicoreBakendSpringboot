package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDate;

/** Delivery status of a delivery note and its schedule (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1). */
public record DeliveryScheduleDTO(
        Long guideId,
        String guideNumber,
        String deliveryStatus,
        String deliveryStatusLabel,
        LocalDate scheduledDate,
        String scheduledPeriod,
        String scheduledPeriodLabel,
        Long vehicleId,
        String vehicleLabel,
        String notDeliveredReason
) {
}
