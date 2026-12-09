package mz.multicore.erp.modules.comercial.service;

import java.time.LocalDateTime;

/**
 * Dados da prova de entrega para o PDF da guia (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2): nome, documento,
 * data/hora e assinatura. Uso interno do backend (impressão); nunca sai por um Controller.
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
