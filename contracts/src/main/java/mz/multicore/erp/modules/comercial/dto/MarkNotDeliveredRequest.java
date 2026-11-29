package mz.multicore.erp.modules.comercial.dto;

/**
 * Marcar uma entrega agendada como "Não entregue". O motivo é obrigatório (até 255 caracteres); as regras
 * vivem no serviço (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 */
public record MarkNotDeliveredRequest(String reason) {
}
