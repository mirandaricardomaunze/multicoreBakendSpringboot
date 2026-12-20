package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Complete request for an assisted return of an invoice, to generate a Credit Note. Without a warehouse the
 * goods go back to the invoice's warehouse; the desktop return dialog sends none.
 */
public record SalesReturnWizardRequest(
        @NotNull @Positive Long invoiceId,
        @Size(max = 120) String reason,
        @Positive Long warehouseId,                // null: the invoice's warehouse (SalesReturnWizardProcessor)
        boolean autoApprove,
        @Size(max = 1000) String description,
        @NotEmpty @Size(max = 1000) List<@Valid SalesReturnWizardLineRequest> lines
) {
    public SalesReturnWizardRequest {
        if (reason == null || reason.isBlank()) reason = "RETURN";
        if (lines == null) lines = List.of();
    }
}
