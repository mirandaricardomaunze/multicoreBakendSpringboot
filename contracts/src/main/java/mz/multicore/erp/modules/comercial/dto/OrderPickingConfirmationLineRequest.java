package mz.multicore.erp.modules.comercial.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Quantity checked for a line. Zero is valid: the item sold out and did not leave — the check
 * must say so instead of omitting the line.
 */
public record OrderPickingConfirmationLineRequest(
    @NotNull @Positive Long lineId,
    @NotNull @PositiveOrZero BigDecimal confirmedQuantity,
    @Size(max = 120) String batchNumber
) {}
