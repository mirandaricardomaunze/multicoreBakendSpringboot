package mz.multicore.erp.modules.comercial.dto;

/**
 * Registar a entrega de uma guia agendada (prova de entrega). Nome de quem recebeu obrigatório; documento,
 * assinatura e foto (PNG/JPEG) opcionais. As regras vivem no serviço (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2).
 */
public record ConfirmDeliveryRequest(String receiverName, String receiverDocument, byte[] signature, byte[] photo) {
}
