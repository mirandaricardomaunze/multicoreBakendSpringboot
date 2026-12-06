package mz.multicore.erp.modules.comercial.dto;

/** Uma entrega na agenda do dia: guia, cliente, morada, contacto e estado da entrega. */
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
