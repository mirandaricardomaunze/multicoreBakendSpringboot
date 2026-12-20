package mz.multicore.erp.modules.comercial.service;

import java.time.LocalDateTime;

/**
 * Proof-of-delivery data for the guide PDF (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2): name, document,
 * date/time and signature. Backend internal use (printing); never leaves through a Controller.
 */
public record DeliveryProofPrint(
        String receiverName,
        String receiverDocument,
        LocalDateTime deliveredAt,
        byte[] signature
) {

    public boolean hasSignature() {
        return signature != null && signature.length > 0;
    }
}
