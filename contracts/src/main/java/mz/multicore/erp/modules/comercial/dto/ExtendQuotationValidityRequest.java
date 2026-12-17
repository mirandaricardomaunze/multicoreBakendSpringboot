package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * New validity date of a quotation. An explicit date (and not "N more days") because that is how the
 * concession is agreed with the client — "I will extend the price to you until the 30th".
 */
public record ExtendQuotationValidityRequest(
        @NotNull(message = "A nova data de validade é obrigatória.")
        LocalDate validUntil
) {}
