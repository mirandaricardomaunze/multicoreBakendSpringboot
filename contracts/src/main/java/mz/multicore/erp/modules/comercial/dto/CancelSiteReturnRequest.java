package mz.multicore.erp.modules.comercial.dto;

/**
 * Cancelar uma devolução na obra que ainda vem a caminho do armazém (só a gestão). O motivo é obrigatório
 * (até 255 caracteres); as regras vivem no serviço (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
public record CancelSiteReturnRequest(String reason) {
}
