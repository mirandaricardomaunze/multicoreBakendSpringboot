package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Line of a credit note. Points to a specific {@code InvoiceLine} —
 * product, batch, price and VAT are inherited from that line. The operator only chooses
 * <b>how much</b> to return (limited by the quantity sold minus what was already returned).
 */
public record CreateCreditNoteLineRequest(
        @NotNull Long invoiceLineId,
        @NotNull @Positive BigDecimal quantity
) {}
