package mz.multicore.erp.modules.comercial.dto;

/**
 * Mark a scheduled delivery as "Não entregue". The reason is mandatory (up to 255 characters); the rules
 * live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 */
public record MarkNotDeliveredRequest(String reason) {
}
