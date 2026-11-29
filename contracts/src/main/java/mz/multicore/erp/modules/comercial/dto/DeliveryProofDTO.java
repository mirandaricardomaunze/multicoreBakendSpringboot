package mz.multicore.erp.modules.comercial.dto;

import java.time.LocalDateTime;

/** Prova de entrega de uma guia de remessa (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2). */
public record DeliveryProofDTO(
        Long guideId,
        String guideNumber,
        String deliveryStatus,
        String deliveryStatusLabel,
        String receiverName,
        String receiverDocument,
        LocalDateTime deliveredAt,
        String deliveredBy,
        boolean hasSignature,
        boolean hasPhoto
) {
}
