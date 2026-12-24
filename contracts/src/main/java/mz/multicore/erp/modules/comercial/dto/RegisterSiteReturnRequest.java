package mz.multicore.erp.modules.comercial.dto;



import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Record the return at the work site of a delivered guide: mandatory reason and the quantity returned per guide line.
 * The rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
public record RegisterSiteReturnRequest(@Size(max = 4_000) String reason, @Size(max = 20_000) @Valid List<SiteReturnLineRequest> lines) {
}
