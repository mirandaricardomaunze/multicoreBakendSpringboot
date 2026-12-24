package mz.multicore.erp.modules.pickup.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import mz.multicore.erp.modules.pickup.model.PickupIncidentResolution;

/**
 * Management decision on a "Para rever" provisional pickup slip ({@code docs/LEVANTAMENTO_CONTINGENCIA_SPEC.md} §3.4).
 * {@code invoiceId} is the new invoice of the same client, only for {@code CHARGED_DIFFERENCE}.
 */
public record ResolvePickupIncidentRequest(
        @NotNull(message = "Empresa é obrigatória.") Long companyId,
        @NotNull(message = "Indique a decisão: aceitar, cobrar a diferença ou anular.") PickupIncidentResolution decision,
        @NotBlank(message = "Indique a nota/motivo da decisão.") @Size(max = 4_000) String note,
        Long invoiceId
) {}
