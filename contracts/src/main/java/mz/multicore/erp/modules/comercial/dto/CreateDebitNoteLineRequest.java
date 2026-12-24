package mz.multicore.erp.modules.comercial.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CreateDebitNoteLineRequest(
        @NotBlank @Size(max = 4_000) String description,
        @NotNull @PositiveOrZero BigDecimal amount,
        @PositiveOrZero BigDecimal taxRate
) {}
