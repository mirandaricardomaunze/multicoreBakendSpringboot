package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Individual line to be returned in the return wizard.
 */
public record SalesReturnWizardLineRequest(
        @NotNull @Positive Long invoiceLineId,
        @NotNull @Positive BigDecimal quantity,
        boolean restock
) {}
