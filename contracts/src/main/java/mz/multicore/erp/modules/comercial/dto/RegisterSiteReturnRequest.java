package mz.multicore.erp.modules.comercial.dto;

import java.util.List;

/**
 * Registar a devolução na obra de uma guia entregue: motivo obrigatório e a quantidade devolvida por linha da guia.
 * As regras vivem no serviço (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
public record RegisterSiteReturnRequest(String reason, List<SiteReturnLineRequest> lines) {
}
