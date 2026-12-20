package mz.multicore.erp.modules.comercial.dto;

import java.util.List;

/**
 * Record the return at the work site of a delivered guide: mandatory reason and the quantity returned per guide line.
 * The rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
public record RegisterSiteReturnRequest(String reason, List<SiteReturnLineRequest> lines) {
}
