package mz.multicore.erp.modules.purchases.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

/**
 * @param resolutionNotes how it was resolved (credit note, replacement, waived).
 *                        Mandatory: without an explanation, "resolved" means nothing six months from now.
 */
public record ResolveDiscrepancyRequest(
        @NotBlank(message = "Indique como a divergência foi resolvida.")
        @Size(max = 4_000) String resolutionNotes
) {}
