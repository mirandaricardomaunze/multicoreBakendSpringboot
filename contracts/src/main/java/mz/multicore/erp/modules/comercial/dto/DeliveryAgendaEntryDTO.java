package mz.multicore.erp.modules.comercial.dto;

/** One delivery in the day's agenda: guide, client, address, contact and delivery status. */
public record DeliveryAgendaEntryDTO(
        Long guideId,
        String guideNumber,
        String clientName,
        String address,
        String contact,
        String deliveryStatus,
        String deliveryStatusLabel,
        String notDeliveredReason
) {
}
