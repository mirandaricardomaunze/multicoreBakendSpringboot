package mz.multicore.erp.modules.comercial.dto;

/**
 * Record the delivery of a scheduled guide (proof of delivery). Name of the recipient is mandatory; document,
 * signature and photo (PNG/JPEG) are optional. The rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2).
 */
public record ConfirmDeliveryRequest(String receiverName, String receiverDocument, byte[] signature, byte[] photo) {
}
