package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
/**
 * Mark a scheduled delivery as "Não entregue". The reason is mandatory (up to 255 characters); the rules
 * live in the service (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.1).
 */
public record MarkNotDeliveredRequest(@Size(max = 4_000) String reason) {
}
