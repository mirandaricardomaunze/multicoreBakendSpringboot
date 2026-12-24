package mz.multicore.erp.modules.fiscal.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateWithholdingRequest(
        @NotNull Long companyId,
        @NotNull LocalDate recordDate,
        @NotBlank @Size(max = 255) String beneficiaryName,
        @Size(max = 30) String beneficiaryTaxId,
        @NotBlank @Size(max = 4_000) String serviceDescription,
        @NotNull @Positive BigDecimal baseAmount,
        @NotNull @PositiveOrZero BigDecimal taxRate,
        @NotBlank @Size(max = 255) String taxCategory
) {}
