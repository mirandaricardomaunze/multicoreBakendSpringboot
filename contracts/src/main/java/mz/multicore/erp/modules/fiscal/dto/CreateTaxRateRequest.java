package mz.multicore.erp.modules.fiscal.dto;


import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CreateTaxRateRequest(
        @NotBlank @Size(max = 255) String code,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String type,
        @NotNull @PositiveOrZero @DecimalMax("9.9999") BigDecimal rate,
        @Size(max = 4_000) String legalBasis
) {}
