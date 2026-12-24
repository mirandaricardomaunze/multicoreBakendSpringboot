package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
/**
 * Cancel a return from the work site that is still on its way to the warehouse (management only). The reason is mandatory
 * (up to 255 characters); the rules live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.3).
 */
public record CancelSiteReturnRequest(@Size(max = 4_000) String reason) {
}
