package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
/**
 * Record the delivery of a scheduled guide (proof of delivery). Name of the recipient is mandatory; document,
 * signature and photo (PNG/JPEG) are optional. The rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2).
 */
public record ConfirmDeliveryRequest(@Size(max = 255) String receiverName, @Size(max = 255) String receiverDocument, @Size(max = 3_000_000) byte[] signature, @Size(max = 5_000_000) byte[] photo) {
}
